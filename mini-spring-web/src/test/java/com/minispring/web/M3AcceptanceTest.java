package com.minispring.web;

import com.minispring.context.BeanFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpResponse.BodyHandlers;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * <b>M3 마일스톤 인수 테스트</b> — Phase 3 계획서의 완료 기준을 실제 HTTP로 그대로 확인한다.
 *
 * <pre>
 * GET /hello?name=kim → 200 Hello, kim
 * GET /hello?name=    → 400 오류: 이름이 필요합니다
 * GET /없는경로        → 404
 * POST /hello         → 405
 * </pre>
 */
class M3AcceptanceTest {

    private WebServer server;
    private HttpClient client;

    @BeforeEach
    void startServer() {
        server = new WebServer(new BeanFactory("com.minispring.web.acceptance"), 0);
        server.start();
        client = HttpClient.newHttpClient();
    }

    @AfterEach
    void stopServer() {
        server.stop();
    }

    @Test
    @DisplayName("GET /hello?name=kim → 200 Hello, kim")
    void 정상_요청() throws Exception {
        var response = send("GET", "/hello?name=kim");

        assertEquals(200, response.statusCode());
        assertEquals("Hello, kim", response.body());
    }

    @Test
    @DisplayName("GET /hello?name= → 400, @ExceptionHandler가 만든 본문")
    void 잘못된_입력() throws Exception {
        var response = send("GET", "/hello?name=");

        assertEquals(400, response.statusCode());
        assertEquals("오류: 이름이 필요합니다", response.body());
    }

    @Test
    @DisplayName("GET /없는경로 → 404")
    void 없는_경로() throws Exception {
        var response = send("GET", "/%EC%97%86%EB%8A%94%EA%B2%BD%EB%A1%9C");

        assertEquals(404, response.statusCode());
    }

    @Test
    @DisplayName("POST /hello → 405")
    void 허용되지_않은_메서드() throws Exception {
        var response = send("POST", "/hello?name=kim");

        assertEquals(405, response.statusCode());
        assertEquals("GET", response.headers().firstValue("Allow").orElseThrow());
    }

    @Test
    @DisplayName("필수 파라미터 자체가 없으면 400")
    void 파라미터_누락() throws Exception {
        assertEquals(400, send("GET", "/hello").statusCode());
    }

    private java.net.http.HttpResponse<String> send(String method, String pathAndQuery)
            throws Exception {
        var builder = java.net.http.HttpRequest.newBuilder(
                URI.create("http://localhost:" + server.getPort() + pathAndQuery));
        if ("POST".equals(method)) {
            builder.POST(java.net.http.HttpRequest.BodyPublishers.noBody());
        } else {
            builder.GET();
        }
        return client.send(builder.build(), BodyHandlers.ofString());
    }
}
