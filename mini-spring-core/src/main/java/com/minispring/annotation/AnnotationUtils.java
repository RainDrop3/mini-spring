package com.minispring.annotation;

import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Set;

/**
 * 어노테이션을 <b>재귀적으로</b> 탐색하는 유틸리티.
 *
 * <p>{@code @Service}는 아무 기능도 없다. 그저 {@link Component}를 달고 있을 뿐이고,
 * 그것을 발견하는 것은 이쪽 코드다 — Day 2에서 배운 "어노테이션은 마커일 뿐,
 * 동작은 읽는 쪽이 만든다"가 한 겹 더 확장된 형태.
 * {@code @SpringBootApplication}이 여러 어노테이션의 합성인 것도 같은 원리다.
 *
 * <p><b>{@code visited}가 없으면 무한 재귀에 빠진다.</b> 어노테이션에는 다시
 * 메타 어노테이션이 붙어 있는데, 그 그래프에 순환이 실재하기 때문이다 —
 * {@code @Documented}는 <b>자기 자신으로 어노테이트되어 있다</b>
 * ({@code Documented.class.isAnnotationPresent(Documented.class) == true}).
 * Day 7의 빈 순환 탐지와 완전히 같은 문제를 다른 도메인에서 다시 만나는 셈이다.
 */
public final class AnnotationUtils {

    private AnnotationUtils() {
    }

    /**
     * {@link Component}가 직접 붙어 있거나, 메타 어노테이션을 통해 간접적으로 붙어 있는가?
     */
    public static boolean isComponent(Class<?> type) {
        return hasAnnotation(type, Component.class);
    }

    /**
     * 지정한 어노테이션이 직접 붙어 있거나, 메타 어노테이션을 통해 간접적으로 붙어 있는가?
     * <p>
     * Phase 3에서 {@code @Controller}가 붙은 빈을 찾아야 해서 {@code isComponent}를 일반화했다.
     * 찾는 대상만 파라미터로 빠졌을 뿐 탐색 알고리즘은 그대로다.
     */
    public static boolean hasAnnotation(Class<?> type, Class<? extends Annotation> target) {
        return find(type, target, new HashSet<>());
    }

    private static boolean find(Class<?> type, Class<? extends Annotation> target,
                                Set<Class<? extends Annotation>> visited) {
        if (type.isAnnotationPresent(target)) {
            return true;
        }
        for (Annotation annotation : type.getAnnotations()) {
            Class<? extends Annotation> annotationType = annotation.annotationType();
            // JDK 기본 메타 어노테이션은 탐색해봐야 소득이 없고, 순환의 주범이기도 하다.
            if (isJdkAnnotation(annotationType) || !visited.add(annotationType)) {
                continue;
            }
            if (find(annotationType, target, visited)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 빈 이름으로 쓸 값을 찾는다. 없으면 빈 문자열.
     * <p>
     * {@code @Component("x")}가 직접 붙었으면 그 값을, {@code @Service("x")}처럼
     * 메타 어노테이션을 통한 경우에는 그 어노테이션의 {@code value()}를 읽는다.
     *
     * <p>실제 Spring은 {@code @AliasFor}로 "이 속성은 저 속성의 별칭"임을 선언해
     * 훨씬 일반적으로 처리한다. 우리는 <b>{@code value()}라는 이름의 String 속성</b>이라는
     * 관례에 기대는 단순화 버전 — 이 차이를 인지하는 것이 학습 포인트.
     */
    public static String findComponentValue(Class<?> type) {
        Component direct = type.getAnnotation(Component.class);
        if (direct != null) {
            return direct.value();
        }

        for (Annotation annotation : type.getAnnotations()) {
            Class<? extends Annotation> annotationType = annotation.annotationType();
            if (isJdkAnnotation(annotationType) || !isComponent(annotationType)) {
                continue;
            }
            String value = readValueAttribute(annotation);
            if (!value.isEmpty()) {
                return value;
            }
        }
        return "";
    }

    private static String readValueAttribute(Annotation annotation) {
        try {
            Method value = annotation.annotationType().getDeclaredMethod("value");
            if (value.getReturnType() != String.class) {
                return "";
            }
            return (String) value.invoke(annotation);
        } catch (ReflectiveOperationException e) {
            // value() 속성이 없는 스테레오타입도 정상이다 (이름을 지정하지 않은 것).
            return "";
        }
    }

    private static boolean isJdkAnnotation(Class<? extends Annotation> type) {
        return type.getName().startsWith("java.");
    }
}
