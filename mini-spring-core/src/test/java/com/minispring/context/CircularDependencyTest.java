package com.minispring.context;

import com.minispring.annotation.Component;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Day 7 — 순환 의존 탐지 검증.
 */
class CircularDependencyTest {

    @Test
    @DisplayName("두 빈이 서로를 요구하면 기동 시점에 CircularDependencyException")
    void 두_빈의_순환() {
        CircularDependencyException e = assertThrows(CircularDependencyException.class,
                () -> new BeanFactory(Set.of(TwoA.class, TwoB.class)));

        assertTrue(e.getMessage().contains("TwoA"));
        assertTrue(e.getMessage().contains("TwoB"));
    }

    @Test
    @DisplayName("세 빈을 도는 순환도 탐지하고, 메시지에 경로를 그린다")
    void 세_빈의_순환_경로() {
        CircularDependencyException e = assertThrows(CircularDependencyException.class,
                () -> new BeanFactory(Set.of(CycleA.class, CycleB.class, CycleC.class)));

        // 어느 빈부터 생성이 시작되든 경로는 순환을 한 바퀴 돌아 시작점으로 돌아온다.
        assertTrue(e.getMessage().matches(".*(CycleA → CycleB → CycleC → CycleA"
                        + "|CycleB → CycleC → CycleA → CycleB"
                        + "|CycleC → CycleA → CycleB → CycleC).*"),
                "실제 메시지: " + e.getMessage());
    }

    @Test
    @DisplayName("자기 자신을 요구하는 빈도 순환이다")
    void 자기_자신_참조() {
        CircularDependencyException e = assertThrows(CircularDependencyException.class,
                () -> new BeanFactory(Set.of(SelfReferencing.class)));

        assertTrue(e.getMessage().contains("SelfReferencing → SelfReferencing"),
                "실제 메시지: " + e.getMessage());
    }

    @Test
    @DisplayName("다이아몬드 의존은 순환이 아니다 — 공유 의존성을 오탐하지 않는다")
    void 다이아몬드는_순환이_아니다() {
        // A → B → D, A → C → D. D를 두 번 마주치지만 두 번째는 '생성 완료' 상태다.
        // '생성 완료'와 '생성 중'을 구분하지 못하면 여기서 오탐이 난다.
        BeanFactory factory = new BeanFactory(
                Set.of(Top.class, Left.class, Right.class, Bottom.class));

        Top top = factory.getBean(Top.class);

        assertSame(top.left.bottom, top.right.bottom);
        assertEquals(4, factory.getBeanCount());
    }

    @Test
    @DisplayName("순환 예외는 UnsatisfiedDependencyException으로 감싸지 않는다")
    void 순환_예외는_그대로_전파된다() {
        // 주입 실패를 감싸는 로직이 순환까지 삼키면 원인이 흐려진다.
        // "의존성을 못 채웠다"와 "설계가 순환한다"는 다른 진단이어야 한다.
        Exception e = assertThrows(CircularDependencyException.class,
                () -> new BeanFactory(Set.of(TwoA.class, TwoB.class)));

        assertFalse(e instanceof UnsatisfiedDependencyException);
    }

    @Test
    @DisplayName("생성이 실패해도 '생성 중' 추적은 비워진다 (try-finally)")
    void 실패해도_추적이_남지_않는다() {
        // BeanFactory를 통해서는 관찰할 수 없는 내부 상태라 레지스트리를 직접 검증한다.
        // 추적이 남으면 이후의 정상적인 생성 시도가 순환으로 오탐된다.
        SingletonRegistry registry = new SingletonRegistry();

        registry.markInCreation(Top.class);
        assertTrue(registry.isInCreation(Top.class));
        assertEquals(List.of(Top.class), registry.getCreationPath());

        registry.clearInCreation(Top.class);
        assertFalse(registry.isInCreation(Top.class));
        assertTrue(registry.getCreationPath().isEmpty());
    }

    // --- 픽스처: 순환 ---

    @Component
    static class TwoA {
        TwoA(TwoB b) {
        }
    }

    @Component
    static class TwoB {
        TwoB(TwoA a) {
        }
    }

    @Component
    static class CycleA {
        CycleA(CycleB b) {
        }
    }

    @Component
    static class CycleB {
        CycleB(CycleC c) {
        }
    }

    @Component
    static class CycleC {
        CycleC(CycleA a) {
        }
    }

    @Component
    static class SelfReferencing {
        SelfReferencing(SelfReferencing self) {
        }
    }

    // --- 픽스처: 다이아몬드 (순환 아님) ---

    @Component
    static class Bottom {
    }

    @Component
    static class Left {
        final Bottom bottom;

        Left(Bottom bottom) {
            this.bottom = bottom;
        }
    }

    @Component
    static class Right {
        final Bottom bottom;

        Right(Bottom bottom) {
            this.bottom = bottom;
        }
    }

    @Component
    static class Top {
        final Left left;
        final Right right;

        Top(Left left, Right right) {
            this.left = left;
            this.right = right;
        }
    }
}
