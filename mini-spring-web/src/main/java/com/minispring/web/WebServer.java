package com.minispring.web;

import com.minispring.context.BeanFactory;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * JDK 내장 {@link HttpServer} 위에 {@link DispatcherHandler}를 올리는 어댑터.
 *
 * <p>이 클래스만 {@code com.sun.net.httpserver}를 안다. 프레임워크의 나머지는
 * {@link HttpRequest}/{@link HttpResponse}만 다루므로 기반 기술에 묶이지 않는다.
 *
 * <p><b>왜 서블릿이 아닌가</b>: Servlet API를 쓰면 외부 의존성이 들어오고
 * "본체 코드는 순수 JDK만"이라는 이 프로젝트의 제약이 깨진다. JDK에 내장된 HttpServer는
 * 의존성 0개로 실제 HTTP를 다룰 수 있게 해준다.
 */
public class WebServer {

    private static final int DEFAULT_THREADS = 8;

    private final HttpServer server;
    private final ExecutorService executor;
    private final DispatcherHandler dispatcher;

    public WebServer(BeanFactory beanFactory, int port) {
        this(new DispatcherHandler(new HandlerMapping(beanFactory),
                new ExceptionHandlerRegistry(beanFactory)), port, DEFAULT_THREADS);
    }

    public WebServer(DispatcherHandler dispatcher, int port, int threads) {
        this.dispatcher = dispatcher;
        // 스레드 풀을 명시적으로 준다. 주지 않으면 HttpServer는 요청을 한 줄로 처리해
        // 동시성 문제가 드러나지 않는다 — 실제 서버와 다른 모습이 되어버린다.
        this.executor = Executors.newFixedThreadPool(threads);
        try {
            // 포트 0을 주면 OS가 비어 있는 포트를 골라준다. 테스트에서 포트 충돌을 피하는 방법.
            this.server = HttpServer.create(new InetSocketAddress(port), 0);
        } catch (IOException e) {
            throw new UncheckedIOException("HTTP 서버를 만들 수 없습니다 (port=" + port + ")", e);
        }
        this.server.setExecutor(executor);
        this.server.createContext("/", this::handle);
    }

    public void start() {
        server.start();
    }

    public void stop() {
        server.stop(0);
        executor.shutdown();
        try {
            executor.awaitTermination(2, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** 실제로 열린 포트. 포트 0으로 띄웠을 때 확인용. */
    public int getPort() {
        return server.getAddress().getPort();
    }

    /** HttpExchange ↔ 프레임워크 타입 변환. 어댑터의 본체. */
    private void handle(HttpExchange exchange) throws IOException {
        try {
            HttpResponse response = dispatcher.dispatch(toRequest(exchange));
            write(exchange, response);
        } finally {
            // 닫지 않으면 커넥션이 새고, 클라이언트는 영원히 기다린다.
            exchange.close();
        }
    }

    private HttpRequest toRequest(HttpExchange exchange) throws IOException {
        HttpMethod method = HttpMethod.parse(exchange.getRequestMethod())
                .orElse(HttpMethod.GET);

        Map<String, List<String>> headers = new HashMap<>();
        exchange.getRequestHeaders().forEach((name, values) -> headers.put(name, new ArrayList<>(values)));

        String body;
        try (InputStream in = exchange.getRequestBody()) {
            body = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }

        return new HttpRequest(method,
                exchange.getRequestURI().getPath(),
                exchange.getRequestURI().getRawQuery(),
                headers,
                body);
    }

    private void write(HttpExchange exchange, HttpResponse response) throws IOException {
        // 인코딩을 명시하지 않으면 클라이언트가 제멋대로 추측해 한글이 깨진다.
        exchange.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
        response.getHeaders().forEach((name, value) -> exchange.getResponseHeaders().set(name, value));

        byte[] bytes = response.getBody().getBytes(StandardCharsets.UTF_8);
        // 길이는 문자 수가 아니라 바이트 수다. 한글은 UTF-8에서 3바이트라
        // String.length()를 넘기면 응답이 잘린다.
        exchange.sendResponseHeaders(response.getStatus().getCode(), bytes.length);

        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }
}
