package com.minispring.context;

import com.minispring.annotation.Component;
import com.minispring.annotation.PostConstruct;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 빈 생명주기 콜백 검증 — 스프린트 계획서 Phase 2(7/10) 항목.
 */
class PostConstructTest {

    @Test
    @DisplayName("@PostConstruct 메서드가 호출된다")
    void 콜백이_호출된다() {
        BeanFactory factory = new BeanFactory(Set.of(SimpleBean.class));

        assertTrue(factory.getBean(SimpleBean.class).initialized);
    }

    @Test
    @DisplayName("의존성 주입이 끝난 뒤에 호출된다 — 콜백에서 주입된 빈을 쓸 수 있다")
    void 주입_후에_호출된다() {
        // 이것이 @PostConstruct의 존재 이유다. 생성자에서는 "모든 의존성이 준비된 상태"를
        // 보장할 수 없는 경우가 있고, 무거운 초기화를 생성자에 넣고 싶지도 않다.
        BeanFactory factory = new BeanFactory(Set.of(Warmer.class, DataSource.class));

        Warmer warmer = factory.getBean(Warmer.class);

        assertEquals(List.of("row1", "row2"), warmer.cache);
        assertSame(factory.getBean(DataSource.class), warmer.dataSource);
    }

    @Test
    @DisplayName("싱글톤이므로 콜백도 한 번만 실행된다")
    void 콜백은_한_번만() {
        CountingBean.callCount = 0;

        BeanFactory factory = new BeanFactory(Set.of(CountingBean.class));
        factory.getBean(CountingBean.class);
        factory.getBean(CountingBean.class);

        assertEquals(1, CountingBean.callCount);
    }

    @Test
    @DisplayName("상속 관계에서는 부모의 콜백이 먼저 실행된다")
    void 부모가_먼저() {
        // 생성자 호출 순서와 같은 논리 — 부모가 준비되지 않은 상태에서
        // 자식 초기화가 돌면 안 된다.
        BeanFactory factory = new BeanFactory(Set.of(Child.class));

        assertEquals(List.of("parent", "child"), factory.getBean(Child.class).order);
    }

    @Test
    @DisplayName("자식이 오버라이드하면 한 번만 실행된다")
    void 오버라이드된_콜백은_한_번() {
        BeanFactory factory = new BeanFactory(Set.of(Overriding.class));

        assertEquals(List.of("overridden"), factory.getBean(Overriding.class).order);
    }

    @Test
    @DisplayName("private 콜백도 호출된다")
    void private_콜백() {
        BeanFactory factory = new BeanFactory(Set.of(PrivateCallback.class));

        assertTrue(factory.getBean(PrivateCallback.class).initialized);
    }

    @Test
    @DisplayName("파라미터가 있으면 기동 시점에 예외 — 컨테이너가 무엇을 넣을지 알 수 없다")
    void 파라미터가_있으면_예외() {
        BeanInitializationException e = assertThrows(BeanInitializationException.class,
                () -> new BeanFactory(Set.of(WithParameter.class)));

        assertTrue(e.getMessage().contains("파라미터를 가질 수 없습니다"), e.getMessage());
    }

    @Test
    @DisplayName("한 클래스에 @PostConstruct가 둘이면 예외 — 순서를 정할 수 없다")
    void 둘_이상이면_예외() {
        BeanInitializationException e = assertThrows(BeanInitializationException.class,
                () -> new BeanFactory(Set.of(TwoCallbacks.class)));

        assertTrue(e.getMessage().contains("둘 이상"), e.getMessage());
    }

    @Test
    @DisplayName("콜백이 예외를 던지면 기동에 실패하고, 생성 실패와 구분된다")
    void 콜백_예외는_초기화_실패() {
        BeanInitializationException e = assertThrows(BeanInitializationException.class,
                () -> new BeanFactory(Set.of(FailingCallback.class)));

        assertTrue(e.getMessage().contains("초기화 콜백이 실패"), e.getMessage());
        assertEquals("의도된 초기화 실패", e.getCause().getMessage());
    }

    @Test
    @DisplayName("콜백이 없는 빈은 아무 영향도 받지 않는다")
    void 콜백이_없어도_정상() {
        BeanFactory factory = new BeanFactory(Set.of(NoCallback.class));

        assertEquals(1, factory.getBeanCount());
    }

    // --- 픽스처 ---

    @Component
    static class SimpleBean {
        boolean initialized;

        @PostConstruct
        void init() {
            initialized = true;
        }
    }

    @Component
    static class DataSource {
        List<String> loadAll() {
            return List.of("row1", "row2");
        }
    }

    @Component
    static class Warmer {
        final DataSource dataSource;
        List<String> cache;

        Warmer(DataSource dataSource) {
            this.dataSource = dataSource;
            // 생성자 시점에는 아직 캐시를 채우지 않는다 — "만들기"와 "준비하기"의 분리
        }

        @PostConstruct
        void warmUp() {
            cache = dataSource.loadAll();
        }
    }

    @Component
    static class CountingBean {
        static int callCount;

        @PostConstruct
        void init() {
            callCount++;
        }
    }

    static class Parent {
        final List<String> order = new ArrayList<>();

        @PostConstruct
        void initParent() {
            order.add("parent");
        }
    }

    @Component
    static class Child extends Parent {
        @PostConstruct
        void initChild() {
            order.add("child");
        }
    }

    static class OverriddenParent {
        final List<String> order = new ArrayList<>();

        @PostConstruct
        void init() {
            order.add("parent");
        }
    }

    @Component
    static class Overriding extends OverriddenParent {
        @Override
        @PostConstruct
        void init() {
            order.add("overridden");
        }
    }

    @Component
    static class PrivateCallback {
        boolean initialized;

        @PostConstruct
        private void init() {
            initialized = true;
        }
    }

    @Component
    static class WithParameter {
        @PostConstruct
        void init(String unexpected) {
        }
    }

    @Component
    static class TwoCallbacks {
        @PostConstruct
        void first() {
        }

        @PostConstruct
        void second() {
        }
    }

    @Component
    static class FailingCallback {
        @PostConstruct
        void init() {
            throw new IllegalStateException("의도된 초기화 실패");
        }
    }

    @Component
    static class NoCallback {
    }
}
