package com.minispring.context;

import com.minispring.annotation.Autowired;
import com.minispring.annotation.Component;
import com.minispring.sample.MemberRepository;
import com.minispring.sample.MemberService;
import com.minispring.sample.MemoryMemberRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Day 6 — 생성자 주입과 의존성 재귀 해결 검증 (= M2 완료 기준의 절반).
 */
class DependencyInjectionTest {

    @BeforeEach
    void resetCounter() {
        Shared.instanceCount = 0;
    }

    @Test
    @DisplayName("M2: 주입된 의존성은 컨테이너가 관리하는 바로 그 싱글톤이다")
    void 주입된_의존성은_컨테이너의_싱글톤이다() {
        BeanFactory factory = new BeanFactory("com.minispring.sample");

        MemberService service = factory.getBean(MemberService.class);

        assertSame(factory.getBean(MemberRepository.class), service.getRepository());
        assertEquals("member-1", service.findMember(1L));
    }

    @Test
    @DisplayName("인터페이스 타입 파라미터에 구현체가 주입된다")
    void 인터페이스_파라미터에_구현체가_주입된다() {
        BeanFactory factory = new BeanFactory("com.minispring.sample");

        // MemberService의 생성자 파라미터는 MemberRepository(인터페이스)다.
        assertInstanceOf(MemoryMemberRepository.class,
                factory.getBean(MemberService.class).getRepository());
    }

    @Test
    @DisplayName("의존 체인이 깊어도 재귀적으로 해결된다 (A → B → C)")
    void 깊은_의존_체인() {
        BeanFactory factory = new BeanFactory(Set.of(LevelA.class, LevelB.class, LevelC.class));

        LevelA a = factory.getBean(LevelA.class);

        assertSame(factory.getBean(LevelB.class), a.b);
        assertSame(factory.getBean(LevelC.class), a.b.c);
    }

    @Test
    @DisplayName("공유 의존성은 한 번만 생성된다 — 캐시 조회가 재귀의 종료 조건")
    void 공유_의존성은_한_번만_생성된다() {
        // A → Shared, B → Shared. 캐시를 확인하지 않으면 Shared가 두 번 만들어져
        // '싱글톤'이 조용히 깨진다. 예외가 나지 않으므로 눈치채기 어려운 종류의 버그.
        BeanFactory factory = new BeanFactory(
                Set.of(ConsumerA.class, ConsumerB.class, Shared.class));

        assertEquals(1, Shared.instanceCount);
        assertSame(factory.getBean(ConsumerA.class).shared,
                factory.getBean(ConsumerB.class).shared);
    }

    @Test
    @DisplayName("정의 등록 순서가 어떻든 결과는 같다 — 선언은 순서와 무관하다")
    void 등록_순서에_의존하지_않는다() {
        // 의존 대상(LevelC)이 마지막에 등록되든 처음에 등록되든 동일해야 한다.
        // 2단계 초기화를 하지 않았다면 여기서 순서에 따라 실패했을 것.
        Set<Class<?>> forward = new LinkedHashSet<>(
                List.of(LevelA.class, LevelB.class, LevelC.class));
        Set<Class<?>> reversed = new LinkedHashSet<>(
                List.of(LevelC.class, LevelB.class, LevelA.class));

        for (Set<Class<?>> order : List.of(forward, reversed)) {
            BeanFactory factory = new BeanFactory(order);
            LevelA a = factory.getBean(LevelA.class);

            assertEquals(3, factory.getBeanCount());
            assertSame(factory.getBean(LevelB.class), a.b);
            assertSame(factory.getBean(LevelC.class), a.b.c);
        }
    }

    @Test
    @DisplayName("@Autowired로 지정한 생성자가 주입에 쓰인다")
    void autowired로_지정한_생성자가_쓰인다() {
        BeanFactory factory = new BeanFactory(Set.of(PicksAnnotated.class, LevelC.class));

        assertSame(factory.getBean(LevelC.class), factory.getBean(PicksAnnotated.class).c);
    }

    @Test
    @DisplayName("주입 실패 메시지에는 '누가' 필요로 했는지가 담긴다")
    void 주입_실패_메시지에_요구자가_담긴다() {
        // LevelC를 빼면 LevelB가 주입받을 수 없다.
        UnsatisfiedDependencyException e = assertThrows(UnsatisfiedDependencyException.class,
                () -> new BeanFactory(Set.of(LevelA.class, LevelB.class)));

        assertInstanceOf(NoSuchBeanException.class, e.getCause());
        assertTrue(e.getMessage().contains("LevelB"), "누가 필요로 했는지");
        assertTrue(e.getMessage().contains("LevelC"), "무엇이 없는지");
    }

    // --- 픽스처 ---

    @Component
    static class LevelC {
    }

    @Component
    static class LevelB {
        final LevelC c;

        LevelB(LevelC c) {
            this.c = c;
        }
    }

    @Component
    static class LevelA {
        final LevelB b;

        LevelA(LevelB b) {
            this.b = b;
        }
    }

    @Component
    static class Shared {
        static int instanceCount;

        Shared() {
            instanceCount++;
        }
    }

    @Component
    static class ConsumerA {
        final Shared shared;

        ConsumerA(Shared shared) {
            this.shared = shared;
        }
    }

    @Component
    static class ConsumerB {
        final Shared shared;

        ConsumerB(Shared shared) {
            this.shared = shared;
        }
    }

    @Component
    static class PicksAnnotated {
        final LevelC c;

        PicksAnnotated() {
            this.c = null;
        }

        @Autowired
        PicksAnnotated(LevelC c) {
            this.c = c;
        }
    }
}
