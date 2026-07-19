package com.minispring.scanner;

import com.minispring.annotation.AnnotationUtils;
import com.minispring.annotation.Component;

import java.io.File;
import java.lang.reflect.Modifier;
import java.net.URL;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Enumeration;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;

/**
 * 지정한 패키지 이하를 훑어 {@link Component}가 붙은 클래스를 찾아내는 스캐너.
 *
 * <h2>동작 원리</h2>
 * <ol>
 *   <li>패키지명을 경로로 변환한다 ({@code com.minispring.sample} → {@code com/minispring/sample})</li>
 *   <li>{@link ClassLoader#getResources(String)}로 그 경로에 해당하는 실제 위치(URL)들을 얻는다.
 *       "클래스패스"란 결국 클래스로더가 뒤지는 디렉토리 목록이고, 같은 패키지가
 *       여러 위치(예: main 출력 디렉토리 + test 출력 디렉토리)에 나뉘어 있을 수 있으므로
 *       단수가 아니라 <b>복수</b>의 URL이 돌아온다.</li>
 *   <li>각 디렉토리를 재귀 순회하며 {@code .class} 파일을 모은다</li>
 *   <li>파일 경로를 FQCN으로 역변환해 클래스를 로드한다</li>
 *   <li>{@code @Component}가 붙은, 인스턴스화 가능한 클래스만 남긴다</li>
 * </ol>
 *
 * <h2>실제 Spring과의 차이</h2>
 * Spring은 {@code Class.forName()}으로 클래스를 로드하지 않고 ASM으로 바이트코드의
 * 어노테이션 메타데이터만 읽는다. 후보가 아닌 클래스까지 전부 JVM에 로드하는 비용과
 * 부작용(static 초기화)을 피하기 위해서다. 여기서는 순수 JDK 제약 때문에
 * {@code Class.forName(name, false, loader)}로 <b>초기화만 지연</b>시키는 선에서 타협한다.
 *
 * <h2>범위 제한</h2>
 * 파일시스템 디렉토리만 스캔한다. JAR 내부({@code jar:} 프로토콜)는 Phase 1 범위 밖 —
 * 원리는 동일하고 {@code JarFile} 순회로 바뀔 뿐이다.
 */
public class ComponentScanner {

    private static final String CLASS_FILE_SUFFIX = ".class";

    private final ClassLoader classLoader;

    public ComponentScanner() {
        // 컨텍스트 클래스로더를 쓰는 이유: 클래스로더는 부모에게 위임하는 계층 구조라서,
        // 이 클래스를 로드한 로더가 애플리케이션 클래스를 못 볼 수도 있다
        // (프레임워크가 별도 로더로 로드된 경우). 실행 스레드가 아는 로더를 쓰는 것이 안전하다.
        this(Thread.currentThread().getContextClassLoader());
    }

    public ComponentScanner(ClassLoader classLoader) {
        this.classLoader = classLoader;
    }

    /**
     * @param basePackage 스캔 시작 패키지 (하위 패키지 포함)
     * @return {@code @Component}가 붙은 인스턴스화 가능한 클래스 집합
     */
    public Set<Class<?>> scan(String basePackage) {
        if (basePackage == null || basePackage.isBlank()) {
            throw new IllegalArgumentException("basePackage는 비어 있을 수 없습니다.");
        }

        Set<Class<?>> candidates = findAllClasses(basePackage);
        Set<Class<?>> components = new LinkedHashSet<>();
        for (Class<?> candidate : candidates) {
            if (isComponent(candidate)) {
                components.add(candidate);
            }
        }
        return components;
    }

    /** 필터링 전, 해당 패키지 이하의 모든 클래스. 테스트·디버깅용으로 열어둔다. */
    public Set<Class<?>> findAllClasses(String basePackage) {
        String path = basePackage.replace('.', '/');
        Set<Class<?>> classes = new LinkedHashSet<>();

        for (URL resource : getResources(path)) {
            if (!"file".equals(resource.getProtocol())) {
                continue; // JAR 등은 Phase 1 범위 밖
            }
            File directory = new File(decode(resource.getPath()));
            collectClasses(directory, basePackage, classes);
        }
        return classes;
    }

    private Iterable<URL> getResources(String path) {
        try {
            Enumeration<URL> resources = classLoader.getResources(path);
            return Collections.list(resources);
        } catch (Exception e) {
            throw new IllegalStateException("클래스패스에서 경로를 읽지 못했습니다: " + path, e);
        }
    }

    /**
     * URL의 path는 공백·한글 등이 퍼센트 인코딩되어 있다
     * (예: {@code 계절학기} → {@code %EA%B3%84%EC%A0%88...}).
     * 디코딩하지 않고 File에 넘기면 "그런 디렉토리 없음"이 되어 스캔 결과가 조용히 0개가 된다.
     * 현재 프로젝트 경로에 한글이 포함되어 있어 반드시 필요한 처리.
     */
    private String decode(String urlPath) {
        try {
            return URLDecoder.decode(urlPath, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            return urlPath;
        }
    }

    private void collectClasses(File directory, String packageName, Set<Class<?>> collected) {
        File[] files = directory.listFiles();
        if (files == null) {
            return;
        }

        for (File file : files) {
            if (file.isDirectory()) {
                // 하위 패키지 재귀 스캔. 디렉토리명에 '.'이 들어가면 패키지가 아니므로 건너뛴다.
                if (file.getName().indexOf('.') >= 0) {
                    continue;
                }
                collectClasses(file, packageName + "." + file.getName(), collected);
            } else if (file.getName().endsWith(CLASS_FILE_SUFFIX)) {
                String simpleName = file.getName()
                        .substring(0, file.getName().length() - CLASS_FILE_SUFFIX.length());
                loadClass(packageName + "." + simpleName).ifPresent(collected::add);
            }
        }
    }

    private Optional<Class<?>> loadClass(String fqcn) {
        try {
            // initialize=false — 스캔은 "메타정보 조회"일 뿐이므로 static 블록을 실행시키지 않는다.
            // 실제 빈 생성 시점(BeanFactory)에 비로소 초기화된다.
            return Optional.of(Class.forName(fqcn, false, classLoader));
        } catch (ClassNotFoundException | LinkageError e) {
            // 클래스패스에 .class 파일은 있으나 의존 클래스가 없는 경우 등.
            // 스캔 전체를 실패시키지 않고 해당 클래스만 건너뛴다.
            return Optional.empty();
        }
    }

    /**
     * 빈 후보인지 판정한다.
     * <p>
     * {@code @Component}가 직접 붙었거나 {@code @Service}처럼 <b>메타 어노테이션을 통해</b>
     * 간접적으로 붙은 경우를 모두 인정한다({@link AnnotationUtils#isComponent}).
     * <p>
     * 어노테이션이 붙어 있어도 <b>인스턴스화할 수 없는 타입</b>은 제외한다.
     * 인터페이스·추상클래스·어노테이션·enum·합성(synthetic) 클래스,
     * 그리고 바깥 인스턴스가 있어야 만들 수 있는 non-static 내부 클래스가 그렇다.
     * ({@code @Service} 같은 스테레오타입 어노테이션 <b>자신</b>도 이 검사에서 걸러진다)
     */
    private boolean isComponent(Class<?> clazz) {
        if (!AnnotationUtils.isComponent(clazz)) {
            return false;
        }
        if (clazz.isInterface() || clazz.isAnnotation() || clazz.isEnum()
                || clazz.isSynthetic() || clazz.isAnonymousClass() || clazz.isLocalClass()) {
            return false;
        }
        if (Modifier.isAbstract(clazz.getModifiers())) {
            return false;
        }
        return !(clazz.isMemberClass()
                && !Modifier.isStatic(clazz.getModifiers()));
    }
}
