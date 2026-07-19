package com.example.bench;

import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;

import java.lang.reflect.Method;
import java.util.concurrent.TimeUnit;

/**
 * Phase 1에서 "리플렉션은 느리다"고 배운 것을 숫자로 확인한다.
 *
 * <p>보고 싶은 것은 두 가지다.
 * <ol>
 *   <li>직접 호출 대비 리플렉션 호출이 얼마나 느린가</li>
 *   <li><b>메서드 탐색을 캐싱하는 것</b>이 얼마나 중요한가
 *       — 우리가 {@code HandlerMethod}에 {@code Method}를 담아둔 이유</li>
 * </ol>
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@State(Scope.Benchmark)
@Fork(1)
public class ReflectionBenchmark {

    private Target target;
    private Method cachedMethod;
    private Method cachedAccessibleMethod;

    @Setup
    public void setUp() throws Exception {
        target = new Target();
        cachedMethod = Target.class.getDeclaredMethod("compute", int.class);
        cachedAccessibleMethod = Target.class.getDeclaredMethod("compute", int.class);
        cachedAccessibleMethod.setAccessible(true);
    }

    /** 기준선 — 평범한 자바 메서드 호출. */
    @Benchmark
    public int directCall() {
        return target.compute(42);
    }

    /** 우리 프레임워크가 실제로 하는 것 — 미리 찾아둔 Method로 invoke. */
    @Benchmark
    public Object cachedReflection() throws Exception {
        return cachedMethod.invoke(target, 42);
    }

    /** setAccessible(true)가 접근 검사를 건너뛰게 해주는지 확인. */
    @Benchmark
    public Object cachedReflectionAccessible() throws Exception {
        return cachedAccessibleMethod.invoke(target, 42);
    }

    /** 캐싱하지 않았다면 — 호출할 때마다 메서드를 다시 찾는다. */
    @Benchmark
    public Object lookupEveryTime() throws Exception {
        return Target.class.getDeclaredMethod("compute", int.class).invoke(target, 42);
    }

    public static class Target {
        public int compute(int value) {
            return value * 2 + 1;
        }
    }
}
