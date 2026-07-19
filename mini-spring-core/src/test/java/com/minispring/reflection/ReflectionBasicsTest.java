package com.minispring.reflection;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Day 1 — 리플렉션 API 학습 테스트.
 * <p>
 * 실습 결과를 테스트로 남겨두면 실행·검증·기록이 동시에 된다.
 * 여기서 익히는 API가 그대로 Day 3의 ComponentScanner, Day 4의 BeanFactory 재료가 된다.
 */
class ReflectionBasicsTest {

    @Test
    @DisplayName("Class 객체를 얻는 3가지 방법은 모두 같은 인스턴스를 가리킨다")
    void class_객체를_얻는_3가지_방법() throws Exception {
        Class<?> byLiteral = ReflectionTarget.class;
        Class<?> byInstance = new ReflectionTarget().getClass();
        Class<?> byName = Class.forName("com.minispring.reflection.ReflectionTarget");

        // 하나의 클래스로더가 로드한 클래스의 Class 객체는 JVM 안에 단 하나뿐이다.
        // (메서드 영역에 보관되는 메타데이터 — 리플렉션은 이걸 읽는 API)
        assertSame(byLiteral, byInstance);
        assertSame(byLiteral, byName);
    }

    @Test
    @DisplayName("getFields()는 상속 포함 public만, getDeclaredFields()는 해당 클래스의 전체 필드를 준다")
    void getFields와_getDeclaredFields의_차이() {
        List<String> publicFields = Arrays.stream(ReflectionTarget.class.getFields())
                .map(Field::getName)
                .toList();
        List<String> declaredFields = Arrays.stream(ReflectionTarget.class.getDeclaredFields())
                .map(Field::getName)
                .toList();

        assertEquals(List.of("publicField"), publicFields);
        assertTrue(declaredFields.containsAll(List.of("publicField", "secret", "count")));

        // 컨테이너는 private 필드에도 주입해야 하므로 언제나 getDeclared* 계열을 쓴다.
        assertFalse(publicFields.contains("secret"));
    }

    @Test
    @DisplayName("선언된 메서드·생성자 메타정보를 조회할 수 있다")
    void 메서드와_생성자_메타정보_조회() {
        List<String> methods = Arrays.stream(ReflectionTarget.class.getDeclaredMethods())
                .map(Method::getName)
                .toList();
        assertTrue(methods.containsAll(List.of("getSecret", "greet", "increase")));

        // 생성자는 2개(public 기본 생성자 + private String 생성자)
        Constructor<?>[] constructors = ReflectionTarget.class.getDeclaredConstructors();
        assertEquals(2, constructors.length);
    }

    @Test
    @DisplayName("기본 생성자로 인스턴스를 동적 생성한다 — BeanFactory가 빈을 만드는 방식")
    void 기본_생성자로_인스턴스_생성() throws Exception {
        Object instance = ReflectionTarget.class.getDeclaredConstructor().newInstance();

        assertTrue(instance instanceof ReflectionTarget);
        assertEquals("기본 생성자", ((ReflectionTarget) instance).getSecret());

        // newInstance()는 호출할 때마다 새 객체를 만든다.
        // "빈이 싱글톤"인 것은 JVM이 보장해주는 게 아니라 컨테이너가 Map에 캐싱하기 때문 (Day 4).
        Object another = ReflectionTarget.class.getDeclaredConstructor().newInstance();
        assertNotSame(instance, another);
    }

    @Test
    @DisplayName("setAccessible(true)로 private 생성자·필드·메서드에 접근할 수 있다")
    void private_멤버_접근() throws Exception {
        // 1) private 생성자 — Spring이 private 생성자로도 빈을 만들 수 있는 이유
        Constructor<ReflectionTarget> privateCtor =
                ReflectionTarget.class.getDeclaredConstructor(String.class);
        assertThrows(IllegalAccessException.class, () -> privateCtor.newInstance("차단됨"));

        privateCtor.setAccessible(true);
        ReflectionTarget target = privateCtor.newInstance("리플렉션으로 생성");
        assertEquals("리플렉션으로 생성", target.getSecret());

        // 2) private 필드 주입 — @Autowired 필드 주입의 원리
        Field secret = ReflectionTarget.class.getDeclaredField("secret");
        secret.setAccessible(true);
        secret.set(target, "주입된 값");
        assertEquals("주입된 값", target.getSecret());

        // 3) private 메서드 호출 — @PostConstruct 같은 라이프사이클 콜백의 원리
        Method increase = ReflectionTarget.class.getDeclaredMethod("increase", int.class);
        increase.setAccessible(true);
        assertEquals(5, increase.invoke(target, 5));
        assertEquals(8, increase.invoke(target, 3));
    }

    @Test
    @DisplayName("public 메서드를 리플렉션으로 호출한다")
    void 메서드_invoke() throws Exception {
        ReflectionTarget target = new ReflectionTarget();
        Method greet = ReflectionTarget.class.getDeclaredMethod("greet", String.class);

        // invoke의 반환 타입은 Object — 원시 타입은 박싱된다(리플렉션이 느린 이유 중 하나).
        assertEquals("안녕하세요, 민규", greet.invoke(target, "민규"));
    }

    @Test
    @DisplayName("클래스 이름 문자열만으로 인스턴스 생성 → 필드 주입 → 메서드 호출까지 해낸다 (Day 1 완료 기준)")
    void 문자열에서_시작해_객체를_다루는_전_과정() throws Exception {
        String fqcn = "com.minispring.reflection.ReflectionTarget";

        Class<?> clazz = Class.forName(fqcn);
        Object bean = clazz.getDeclaredConstructor().newInstance();

        Field secret = clazz.getDeclaredField("secret");
        secret.setAccessible(true);
        secret.set(bean, "컨테이너가 주입");

        Method getSecret = clazz.getDeclaredMethod("getSecret");
        assertEquals("컨테이너가 주입", getSecret.invoke(bean));
    }

    @Test
    @DisplayName("Class.forName(name, false, loader)는 클래스를 로드하되 초기화(static 블록)는 미룬다")
    void 클래스_로딩과_초기화의_분리() throws Exception {
        String probeName = "com.minispring.reflection.StaticInitProbe";
        ClassLoader loader = Thread.currentThread().getContextClassLoader();

        assertFalse(InitFlag.probeInitialized, "테스트 시작 시점엔 아직 로드조차 안 된 상태여야 한다");

        // initialize=false: 로딩·링크만 하고 static 초기화는 하지 않는다.
        // Day 3의 스캐너는 어노테이션 메타정보만 보면 되므로 이 형태를 쓴다.
        // (실제 Spring은 아예 로딩도 하지 않고 ASM으로 바이트코드만 읽는다.)
        Class<?> lazy = Class.forName(probeName, false, loader);
        assertFalse(InitFlag.probeInitialized, "아직 static 블록이 실행되면 안 된다");

        // 어노테이션 조회 정도는 초기화 없이도 가능하다.
        assertEquals(0, lazy.getDeclaredAnnotations().length);
        assertFalse(InitFlag.probeInitialized);

        // 인스턴스를 만드는 순간(= 첫 능동 사용) 비로소 초기화된다.
        lazy.getDeclaredConstructor().newInstance();
        assertTrue(InitFlag.probeInitialized);
    }
}
