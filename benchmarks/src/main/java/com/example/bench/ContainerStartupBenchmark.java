package com.example.bench;

import com.minispring.context.BeanFactory;
import com.minispring.scanner.ComponentScanner;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Param;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;

import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * 빈 개수에 따라 컨테이너 기동 시간이 어떻게 늘어나는가.
 *
 * <p>측정 대상 패키지({@code p10}, {@code p100}, {@code p500})는 빌드 시점에 생성된다
 * ({@code generateBeans} 태스크).
 *
 * <p><b>스캔과 생성을 나눠 재는 이유</b>: 둘 중 어느 쪽이 비용의 주범인지 알아야
 * "{@code @ComponentScan}의 basePackage를 좁혀라"는 조언의 근거를 말할 수 있다.
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MILLISECONDS)
@State(Scope.Benchmark)
@Fork(1)
public class ContainerStartupBenchmark {

    @Param({"10", "100", "500"})
    public int beanCount;

    private String basePackage;
    private Set<Class<?>> preScanned;

    @Setup
    public void setUp() {
        basePackage = "com.example.bench.beans.p" + beanCount;
        preScanned = new ComponentScanner().scan(basePackage);
        if (preScanned.size() != beanCount) {
            throw new IllegalStateException(
                    "생성된 빈 개수가 다릅니다: " + preScanned.size() + " != " + beanCount);
        }
    }

    /** 스캔만 — 클래스패스 순회 + Class.forName + 어노테이션 판별 */
    @Benchmark
    public int scanOnly() {
        return new ComponentScanner().scan(basePackage).size();
    }

    /** 인스턴스 생성만 — 스캔 결과를 미리 넘겨준다 */
    @Benchmark
    public int instantiateOnly() {
        return new BeanFactory(preScanned).getBeanCount();
    }

    /** 전체 기동 — 스캔 + 생성 */
    @Benchmark
    public int fullStartup() {
        return new BeanFactory(basePackage).getBeanCount();
    }
}
