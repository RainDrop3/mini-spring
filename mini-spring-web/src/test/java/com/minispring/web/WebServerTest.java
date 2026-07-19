package com.minispring.web;

import com.minispring.context.BeanFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Day 10 — 실제 HTTP로 동작을 검증한다 (= Day 10 완료 기준).
 * <p>
 * 클라이언트는 JDK 11+ 내장 {@link HttpClient} — 여기서도 의존성이 늘지 않는다.
 */
class WebServerTest {

    private WebServer server;
    private HttpClient client;

    @BeforeEach
    void startServer() {
        // 포트 0 = OS가 비어 있는 포트를 자동 할당.
        // 고정 포트를 쓰면 이미 뜬 서버와 충돌하거나 CI에서 깨진다.
        server = new WebServer(new BeanFactory("com.minispring.web.dispatch"), 0);
        server.start();
        client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
    }

    @AfterEach
    void stopServer() {
        server.stop();
    }

    @Test
    @DisplayName("M3 진행 확인: 실제 HTTP 요청이 컨트롤러 빈의 메서드를 실행시킨다")
    void 실제_요청이_핸들러를_호출한다() throws Exception {
        var response = get("/hello");

        assertEquals(200, response.statusCode());
        // 한글이 깨지지 않는다 = Content-Type charset과 바이트 길이 계산이 맞다.
        assertEquals("안녕하세요", response.body());
    }

    @Test
    @DisplayName("응답 Content-Type에 charset이 명시된다")
    void 인코딩_명시() throws Exception {
        var response = get("/hello");

        assertEquals("text/plain; charset=utf-8",
                response.headers().firstValue("Content-Type").orElseThrow());
    }

    @Test
    @DisplayName("없는 경로는 404")
    void 존재하지_않는_경로() throws Exception {
        assertEquals(404, get("/없는경로").statusCode());
    }

    @Test
    @DisplayName("허용되지 않은 메서드는 405 + Allow 헤더")
    void 허용되지_않은_메서드() throws Exception {
        var request = java.net.http.HttpRequest.newBuilder(uri("/orders"))
                .DELETE()
                .build();
        var response = client.send(request, BodyHandlers.ofString());

        assertEquals(405, response.statusCode());
        assertEquals("GET, POST", response.headers().firstValue("Allow").orElseThrow());
    }

    @Test
    @DisplayName("POST 요청도 라우팅된다")
    void post_요청() throws Exception {
        var request = java.net.http.HttpRequest.newBuilder(uri("/orders"))
                .POST(java.net.http.HttpRequest.BodyPublishers.ofString(""))
                .build();
        var response = client.send(request, BodyHandlers.ofString());

        assertEquals(200, response.statusCode());
        assertEquals("주문 생성됨", response.body());
    }

    @Test
    @DisplayName("핸들러가 던진 예외는 500으로 응답된다 — 커넥션이 끊기지 않는다")
    void 핸들러_예외() throws Exception {
        var response = get("/boom");

        assertEquals(500, response.statusCode());
        assertTrue(response.body().contains("의도된 폭발"));
    }

    @Test
    @DisplayName("핸들러가 정한 상태 코드가 그대로 나간다")
    void 커스텀_상태_코드() throws Exception {
        assertEquals(400, get("/teapot").statusCode());
    }

    @Test
    @DisplayName("실제 HTTP를 거쳐 한글 쿼리 파라미터가 바인딩된다")
    void 쿼리_파라미터_바인딩_end_to_end() throws Exception {
        // 서버가 rawQuery를 제대로 넘기고, 파서가 퍼센트 인코딩을 푸는지 한 번에 확인한다.
        var request = java.net.http.HttpRequest.newBuilder(
                        URI.create("http://localhost:" + server.getPort()
                                + "/greet?name=%EA%B9%80%EB%AF%BC%EA%B7%9C"))
                .GET().build();
        var response = client.send(request, BodyHandlers.ofString());

        assertEquals(200, response.statusCode());
        assertEquals("김민규님 안녕하세요", response.body());
    }

    @Test
    @DisplayName("필수 쿼리 파라미터가 없으면 400")
    void 필수_파라미터_누락_end_to_end() throws Exception {
        assertEquals(400, get("/greet").statusCode());
    }

    private java.net.http.HttpResponse<String> get(String path)
            throws IOException, InterruptedException {
        var request = java.net.http.HttpRequest.newBuilder(uri(path)).GET().build();
        return client.send(request, BodyHandlers.ofString());
    }

    private URI uri(String path) {
        // 한글 경로를 그대로 URI에 넣을 수 없으므로 create가 인코딩하도록 URI.create 사용.
        return URI.create("http://localhost:" + server.getPort()
                + java.net.URLEncoder.encode(path, java.nio.charset.StandardCharsets.UTF_8)
                .replace("%2F", "/").replace("+", "%20"));
    }
}
