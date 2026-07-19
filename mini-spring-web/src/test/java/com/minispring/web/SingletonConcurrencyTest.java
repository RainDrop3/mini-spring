package com.minispring.web;

import com.minispring.context.BeanFactory;
import com.minispring.web.concurrent.StatefulController;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Day 10 — 싱글톤 빈과 동시성 (실험).
 * <p>
 * Phase 1에서 개념으로만 적었던 "싱글톤 빈은 무상태로"가 왜 규칙인지 실제로 확인한다.
 */
class SingletonConcurrencyTest {

    private static final int CONCURRENT_REQUESTS = 4;

    private BeanFactory factory;
    private WebServer server;
    private HttpClient client;

    @BeforeEach
    void startServer() {
        factory = new BeanFactory("com.minispring.web.concurrent");
        server = new WebServer(factory, 0);
        server.start();
        client = HttpClient.newHttpClient();
    }

    @AfterEach
    void stopServer() {
        server.stop();
    }

    @Test
    @DisplayName("모든 요청이 같은 컨트롤러 인스턴스를 공유한다")
    void 컨트롤러는_싱글톤이다() {
        assertSame(factory.getBean(StatefulController.class),
                factory.getBean(StatefulController.class));
    }

    @Test
    @DisplayName("요청은 여러 스레드가 나눠 처리한다")
    void 요청은_병렬로_처리된다() {
        StatefulController controller = factory.getBean(StatefulController.class);
        controller.expectConcurrentRequests(CONCURRENT_REQUESTS);

        sendConcurrentRequests();

        // 장벽이 열렸다는 것 자체가 증거다 — 단일 스레드였다면 첫 요청이 장벽에서 막혀
        // 2초를 기다린 뒤에야 풀렸을 것이고, 스레드 이름도 하나뿐이었을 것이다.
        assertTrue(controller.getThreadNames().size() > 1,
                "실제로 사용된 스레드: " + controller.getThreadNames());
    }

    @Test
    @DisplayName("싱글톤 빈의 가변 상태는 동시 요청에서 깨진다 — 갱신 손실")
    void 가변_상태는_갱신_손실을_일으킨다() {
        StatefulController controller = factory.getBean(StatefulController.class);
        controller.expectConcurrentRequests(CONCURRENT_REQUESTS);

        sendConcurrentRequests();

        // 요청 4번이면 4를 기대하지만 실제로는 1이다.
        // 네 스레드가 모두 0을 읽은 뒤에 각자 1을 쓰기 때문 — 세 번의 증가가 사라졌다.
        // count++ 가 원자적이지 않다는 사실(읽기·더하기·쓰기 세 단계)이 드러나는 지점.
        assertEquals(1, controller.getCount(),
                "요청 " + CONCURRENT_REQUESTS + "번인데 카운터가 이 값이면 갱신이 손실된 것");

        // 그래서 Spring 빈은 무상태로 설계한다. 상태가 필요하면
        // 지역 변수로 두거나(스레드마다 따로), 원자적 타입/동기화를 쓰거나,
        // 애초에 요청 범위 객체에 담아야 한다.
    }

    private void sendConcurrentRequests() {
        URI uri = URI.create("http://localhost:" + server.getPort() + "/increment");

        List<CompletableFuture<?>> futures = new ArrayList<>();
        for (int i = 0; i < CONCURRENT_REQUESTS; i++) {
            var request = java.net.http.HttpRequest.newBuilder(uri).GET().build();
            futures.add(client.sendAsync(request, BodyHandlers.ofString()));
        }
        CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new)).join();
    }
}
