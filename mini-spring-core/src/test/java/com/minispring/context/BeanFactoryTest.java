package com.minispring.context;

import com.minispring.annotation.Component;
import com.minispring.sample.MemberRepository;
import com.minispring.sample.MemberService;
import com.minispring.sample.MemoryMemberRepository;
import com.minispring.sample.PlainClass;
import com.minispring.sample.sub.OrderService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Day 4 — BeanFactory 검증 (= M1 마일스톤).
 */
class BeanFactoryTest {

    private static final String SAMPLE_PACKAGE = "com.minispring.sample";

    @Test
    @DisplayName("M1: 내가 new 하지 않았는데 객체가 존재하고, 몇 번을 조회해도 같은 인스턴스다")
    void 싱글톤_보장() {
        BeanFactory factory = new BeanFactory(SAMPLE_PACKAGE);

        MemberService a = factory.getBean(MemberService.class);
        MemberService b = factory.getBean(MemberService.class);

        assertSame(a, b);
        assertEquals("hello", a.hello());
    }

    @Test
    @DisplayName("스캔된 @Component만 빈으로 등록된다")
    void 스캔된_컴포넌트만_등록된다() {
        BeanFactory factory = new BeanFactory(SAMPLE_PACKAGE);

        assertEquals(3, factory.getBeanCount());
        assertEquals(
                Set.of(MemberService.class, MemoryMemberRepository.class, OrderService.class),
                factory.getBeans().keySet());
    }

    @Test
    @DisplayName("인터페이스 타입으로 조회하면 구현체 빈을 돌려준다 (isAssignableFrom)")
    void 인터페이스로_조회하면_구현체를_반환한다() {
        BeanFactory factory = new BeanFactory(SAMPLE_PACKAGE);

        MemberRepository repository = factory.getBean(MemberRepository.class);

        assertInstanceOf(MemoryMemberRepository.class, repository);
        // 인터페이스로 조회하든 구현체로 조회하든 같은 싱글톤이다.
        assertSame(factory.getBean(MemoryMemberRepository.class), repository);
        assertEquals("member-1", repository.find(1L));
    }

    @Test
    @DisplayName("@Component 없는 클래스를 조회하면 NoSuchBeanException")
    void 없는_빈_조회() {
        BeanFactory factory = new BeanFactory(SAMPLE_PACKAGE);

        assertThrows(NoSuchBeanException.class, () -> factory.getBean(PlainClass.class));
    }

    @Test
    @DisplayName("같은 타입의 빈이 둘이면 NoUniqueBeanException")
    void 중복_빈_조회() {
        // 스캔 대신 빈 구성을 직접 넘겨, 모호한 상황만 딱 떼어내 재현한다.
        BeanFactory factory = new BeanFactory(Set.of(FirstGreeter.class, SecondGreeter.class));

        NoUniqueBeanException e = assertThrows(NoUniqueBeanException.class,
                () -> factory.getBean(Greeter.class));
        assertTrue(e.getMessage().contains("FirstGreeter"));
        assertTrue(e.getMessage().contains("SecondGreeter"));

        // 구체 타입으로 지정하면 모호함이 사라진다 (Spring의 @Qualifier가 하는 일의 원시적 형태).
        assertInstanceOf(FirstGreeter.class, factory.getBean(FirstGreeter.class));
    }

    @Test
    @DisplayName("컨테이너가 다르면 빈도 다르다 — 싱글톤은 JVM 전역이 아니라 컨테이너 범위다")
    void 싱글톤의_범위는_컨테이너다() {
        BeanFactory first = new BeanFactory(SAMPLE_PACKAGE);
        BeanFactory second = new BeanFactory(SAMPLE_PACKAGE);

        assertNotSame(first.getBean(MemberService.class), second.getBean(MemberService.class));
    }

    @Test
    @DisplayName("private 기본 생성자를 가진 클래스도 빈이 된다")
    void private_생성자도_빈이_된다() {
        BeanFactory factory = new BeanFactory(Set.of(PrivateConstructorBean.class));

        assertInstanceOf(PrivateConstructorBean.class,
                factory.getBean(PrivateConstructorBean.class));
    }

    @Test
    @DisplayName("주입할 수 없는 의존성이 있으면 컨테이너 기동 시점에 바로 실패한다")
    void 주입할_수_없는_의존성이_있으면_기동에_실패한다() {
        // Phase 1에서는 "기본 생성자가 없다"는 이유로 실패하던 클래스다.
        // Phase 2에서는 생성자가 1개뿐이므로 자동 주입 대상이 되고,
        // String 타입의 빈이 없어서 주입에 실패한다 — 버그가 아니라 동작이 바뀐 것.
        UnsatisfiedDependencyException e = assertThrows(UnsatisfiedDependencyException.class,
                () -> new BeanFactory(Set.of(NeedsArgument.class)));

        // 무엇이 없는지(String)와 누가 필요로 했는지(NeedsArgument)가 모두 담겨야 한다.
        assertTrue(e.getMessage().contains("NeedsArgument"));
        assertTrue(e.getMessage().contains("java.lang.String"));
        assertInstanceOf(NoSuchBeanException.class, e.getCause());

        // 즉시 초기화의 이점: 설정 오류가 getBean 호출 시점이 아니라 기동 시점에 드러난다.
    }

    @Test
    @DisplayName("빈 목록은 읽기 전용으로만 노출된다")
    void 빈_목록은_외부에서_변경할_수_없다() {
        BeanFactory factory = new BeanFactory(SAMPLE_PACKAGE);

        assertThrows(UnsupportedOperationException.class,
                () -> factory.getBeans().clear());
    }

    // --- 테스트 전용 픽스처 (sample 패키지를 오염시키지 않도록 여기에 둔다) ---

    interface Greeter {
    }

    @Component
    static class FirstGreeter implements Greeter {
    }

    @Component
    static class SecondGreeter implements Greeter {
    }

    @Component
    static class PrivateConstructorBean {
        private PrivateConstructorBean() {
        }
    }

    @Component
    static class NeedsArgument {
        NeedsArgument(String required) {
        }
    }
}
