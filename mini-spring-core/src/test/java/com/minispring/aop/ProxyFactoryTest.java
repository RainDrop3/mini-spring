package com.minispring.aop;

import com.minispring.annotation.Component;
import com.minispring.annotation.LogExecutionTime;
import com.minispring.context.BeanFactory;
import com.minispring.context.BeansException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 동적 프록시 기반 AOP 검증 — 스프린트 계획서 2장 "(선택) AOP" 항목.
 */
class ProxyFactoryTest {

    @BeforeEach
    void resetLog() {
        ExecutionTimeLog.clear();
        ExecutionTimeLog.setPrintEnabled(false);
    }

    @Test
    @DisplayName("@LogExecutionTime이 붙은 빈은 프록시로 감싸인다")
    void 프록시로_감싸인다() {
        BeanFactory factory = new BeanFactory(Set.of(TimedService.class));

        Calculator bean = factory.getBean(Calculator.class);

        assertTrue(Proxy.isProxyClass(bean.getClass()),
                "실제 타입: " + bean.getClass().getName());
    }

    @Test
    @DisplayName("프록시가 실행 시간을 기록한다 — 원본 코드는 아무것도 모른다")
    void 실행_시간이_기록된다() {
        Calculator calculator = new BeanFactory(Set.of(TimedService.class))
                .getBean(Calculator.class);

        assertEquals(6, calculator.add(2, 4));

        List<ExecutionTimeLog.Entry> entries = ExecutionTimeLog.entries();
        assertEquals(1, entries.size());
        assertEquals("TimedService#add", entries.get(0).signature());
        assertTrue(entries.get(0).nanos() > 0);
    }

    @Test
    @DisplayName("반환값과 인자가 그대로 전달된다 — 프록시는 투명하다")
    void 프록시는_투명하다() {
        Calculator calculator = new BeanFactory(Set.of(TimedService.class))
                .getBean(Calculator.class);

        assertEquals(10, calculator.add(7, 3));
        assertEquals("결과: 10", calculator.describe(10));
    }

    @Test
    @DisplayName("메서드 단위로 붙이면 그 메서드만 측정된다")
    void 메서드_단위_적용() {
        Calculator calculator = new BeanFactory(Set.of(PartiallyTimedService.class))
                .getBean(Calculator.class);

        calculator.add(1, 1);        // @LogExecutionTime 있음
        calculator.describe(2);      // 없음

        List<ExecutionTimeLog.Entry> entries = ExecutionTimeLog.entries();
        assertEquals(1, entries.size());
        assertEquals("PartiallyTimedService#add", entries.get(0).signature());
    }

    @Test
    @DisplayName("어노테이션이 없는 빈은 감싸지 않는다 — 불필요한 프록시를 만들지 않는다")
    void 대상이_아니면_원본_그대로() {
        Calculator bean = new BeanFactory(Set.of(PlainService.class)).getBean(Calculator.class);

        assertFalse(Proxy.isProxyClass(bean.getClass()));
        assertTrue(ExecutionTimeLog.entries().isEmpty());
    }

    @Test
    @DisplayName("예외가 나도 측정 기록은 남는다 — 느린 실패도 정보다")
    void 예외가_나도_기록된다() {
        Calculator calculator = new BeanFactory(Set.of(FailingService.class))
                .getBean(Calculator.class);

        // 원본 예외가 그대로 나와야 한다 (InvocationTargetException으로 감싸이면 안 된다)
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> calculator.add(1, 1));
        assertEquals("의도된 실패", e.getMessage());

        assertEquals(1, ExecutionTimeLog.entries().size());
    }

    @Test
    @DisplayName("프록시가 다른 빈에 주입되면 부가기능도 따라간다")
    void 주입된_의존성에도_적용된다() {
        BeanFactory factory = new BeanFactory(Set.of(TimedService.class, Consumer.class));

        assertEquals(5, factory.getBean(Consumer.class).useCalculator());

        assertEquals(1, ExecutionTimeLog.entries().size());
        assertSame(factory.getBean(Calculator.class), factory.getBean(Consumer.class).calculator);
    }

    @Test
    @DisplayName("인터페이스가 없으면 기동 시점에 예외 — JDK 동적 프록시의 한계를 알린다")
    void 인터페이스가_없으면_예외() {
        // 조용히 원본을 돌려주면 "어노테이션을 붙였는데 아무 일도 안 일어나는" 상황이 된다.
        ProxyCreationException e = assertThrows(ProxyCreationException.class,
                () -> new BeanFactory(Set.of(NoInterfaceService.class)));

        assertTrue(e.getMessage().contains("인터페이스"), e.getMessage());
    }

    @Test
    @DisplayName("프록시된 빈을 구현 클래스 타입으로 조회하면 이유를 알려준다")
    void 구현_클래스로_조회하면_안내한다() {
        BeanFactory factory = new BeanFactory(Set.of(TimedService.class));

        BeansException e = assertThrows(BeansException.class,
                () -> factory.getBean(TimedService.class));

        assertTrue(e.getMessage().contains("인터페이스 타입으로"), e.getMessage());
    }

    // --- 픽스처 ---

    public interface Calculator {
        int add(int a, int b);

        String describe(int value);
    }

    @Component
    @LogExecutionTime
    public static class TimedService implements Calculator {
        @Override
        public int add(int a, int b) {
            return a + b;
        }

        @Override
        public String describe(int value) {
            return "결과: " + value;
        }
    }

    @Component
    public static class PartiallyTimedService implements Calculator {
        @Override
        @LogExecutionTime
        public int add(int a, int b) {
            return a + b;
        }

        @Override
        public String describe(int value) {
            return "결과: " + value;
        }
    }

    @Component
    public static class PlainService implements Calculator {
        @Override
        public int add(int a, int b) {
            return a + b;
        }

        @Override
        public String describe(int value) {
            return "결과: " + value;
        }
    }

    @Component
    @LogExecutionTime
    public static class FailingService implements Calculator {
        @Override
        public int add(int a, int b) {
            throw new IllegalStateException("의도된 실패");
        }

        @Override
        public String describe(int value) {
            return "";
        }
    }

    @Component
    @LogExecutionTime
    public static class NoInterfaceService {
        public int add(int a, int b) {
            return a + b;
        }
    }

    @Component
    public static class Consumer {
        final Calculator calculator;

        public Consumer(Calculator calculator) {
            this.calculator = calculator;
        }

        int useCalculator() {
            return calculator.add(2, 3);
        }
    }
}
