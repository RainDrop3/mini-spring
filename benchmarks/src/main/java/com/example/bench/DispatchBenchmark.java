package com.example.bench;

import com.minispring.context.BeanFactory;
import com.minispring.web.DispatcherHandler;
import com.minispring.web.ExceptionHandlerRegistry;
import com.minispring.web.HandlerMapping;
import com.minispring.web.HttpMethod;
import com.minispring.web.HttpRequest;
import com.minispring.web.HttpResponse;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;

import java.util.concurrent.TimeUnit;

/**
 * 요청 하나를 처리하는 데 걸리는 시간 (HTTP 제외, 순수 디스패치).
 *
 * <p>HTTP 소켓 처리를 빼는 이유: 네트워크가 끼면 프레임워크 비용이 묻혀서 안 보인다.
 * 여기서 재는 것은 <b>매핑 조회 + 인자 바인딩 + 리플렉션 호출</b>의 합이다.
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@State(Scope.Benchmark)
@Fork(1)
public class DispatchBenchmark {

    private DispatcherHandler dispatcher;
    private HttpRequest staticPathRequest;
    private HttpRequest pathVariableRequest;
    private HttpRequest queryParamRequest;
    private HttpRequest notFoundRequest;

    @Setup
    public void setUp() {
        BeanFactory factory = new BeanFactory("com.example.bench.web");
        dispatcher = new DispatcherHandler(
                new HandlerMapping(factory), new ExceptionHandlerRegistry(factory));

        staticPathRequest = HttpRequest.of(HttpMethod.GET, "/bench/plain");
        pathVariableRequest = HttpRequest.of(HttpMethod.GET, "/bench/items/42");
        queryParamRequest = HttpRequest.of(HttpMethod.GET, "/bench/search", "q=spring&size=20");
        notFoundRequest = HttpRequest.of(HttpMethod.GET, "/bench/nowhere");
    }

    /** 인자 없는 정적 경로 — 매핑 조회 + 호출만 */
    @Benchmark
    public HttpResponse staticPath() {
        return dispatcher.dispatch(staticPathRequest);
    }

    /** 경로 변수 — 정규식 매칭 + 디코딩 + 타입 변환이 추가된다 */
    @Benchmark
    public HttpResponse pathVariable() {
        return dispatcher.dispatch(pathVariableRequest);
    }

    /** 쿼리 파라미터 2개 — 쿼리 문자열 파싱이 추가된다 */
    @Benchmark
    public HttpResponse queryParams() {
        return dispatcher.dispatch(queryParamRequest);
    }

    /** 404 — 전체 매핑을 훑고 실패하는 경로의 비용 */
    @Benchmark
    public HttpResponse notFound() {
        return dispatcher.dispatch(notFoundRequest);
    }
}
