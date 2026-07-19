package com.minispring.web;

import com.minispring.context.BeanFactory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Day 10 — 디스패처 검증.
 * <p>
 * 서버를 띄우지 않고 {@link HttpRequest}를 직접 만들어 호출한다.
 * 요청/응답을 추상화해둔 덕에 가능한 일 — HTTP 없이 라우팅 로직만 검증할 수 있다.
 */
class DispatcherHandlerTest {

    private final BeanFactory factory = new BeanFactory("com.minispring.web.dispatch");
    private final DispatcherHandler dispatcher =
            new DispatcherHandler(new HandlerMapping(factory));

    @Test
    @DisplayName("매칭되는 핸들러를 호출하고 반환값을 200으로 감싼다")
    void 정상_처리() {
        HttpResponse response = dispatcher.dispatch(HttpRequest.of(HttpMethod.GET, "/hello"));

        assertEquals(HttpStatus.OK, response.getStatus());
        assertEquals("안녕하세요", response.getBody());
    }

    @Test
    @DisplayName("경로가 없으면 404")
    void 경로가_없으면_404() {
        HttpResponse response = dispatcher.dispatch(HttpRequest.of(HttpMethod.GET, "/없는경로"));

        assertEquals(HttpStatus.NOT_FOUND, response.getStatus());
    }

    @Test
    @DisplayName("경로는 있는데 메서드가 다르면 405 — 404로 뭉뚱그리지 않는다")
    void 메서드가_다르면_405() {
        HttpResponse response = dispatcher.dispatch(HttpRequest.of(HttpMethod.DELETE, "/orders"));

        assertEquals(HttpStatus.METHOD_NOT_ALLOWED, response.getStatus());
        // HTTP 규약: 405 응답은 Allow 헤더로 가능한 메서드를 알려줘야 한다.
        assertEquals("GET, POST", response.getHeaders().get("Allow"));
    }

    @Test
    @DisplayName("같은 경로라도 HTTP 메서드에 따라 다른 핸들러가 호출된다")
    void 메서드별_라우팅() {
        assertEquals("주문 목록",
                dispatcher.dispatch(HttpRequest.of(HttpMethod.GET, "/orders")).getBody());
        assertEquals("주문 생성됨",
                dispatcher.dispatch(HttpRequest.of(HttpMethod.POST, "/orders")).getBody());
    }

    @Test
    @DisplayName("핸들러가 HttpRequest를 받을 수 있다")
    void 요청_객체_주입() {
        HttpResponse response = dispatcher.dispatch(HttpRequest.of(HttpMethod.GET, "/echo"));

        assertEquals("GET /echo", response.getBody());
    }

    @Test
    @DisplayName("핸들러가 HttpResponse를 반환하면 상태 코드를 직접 정할 수 있다")
    void 응답_객체_반환() {
        HttpResponse response = dispatcher.dispatch(HttpRequest.of(HttpMethod.GET, "/teapot"));

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatus());
        assertEquals("잘못된 요청입니다", response.getBody());
    }

    @Test
    @DisplayName("void 핸들러는 빈 본문의 200")
    void void_반환() {
        HttpResponse response = dispatcher.dispatch(HttpRequest.of(HttpMethod.GET, "/void"));

        assertEquals(HttpStatus.OK, response.getStatus());
        assertEquals("", response.getBody());
    }

    @Test
    @DisplayName("핸들러가 던진 예외는 500으로 바뀐다 — InvocationTargetException을 벗겨서")
    void 핸들러_예외는_500() {
        HttpResponse response = dispatcher.dispatch(HttpRequest.of(HttpMethod.GET, "/boom"));

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatus());
        // 벗기지 않았다면 InvocationTargetException이 보였을 것이다.
        assertTrue(response.getBody().contains("IllegalStateException"), response.getBody());
        assertTrue(response.getBody().contains("의도된 폭발"), response.getBody());
    }

    @Test
    @DisplayName("채울 수 없는 파라미터는 500 — 조용히 null을 넣지 않는다")
    void 지원하지_않는_파라미터는_500() {
        HttpResponse response = dispatcher.dispatch(HttpRequest.of(HttpMethod.GET, "/unsupported"));

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatus());
        assertTrue(response.getBody().contains("UnsupportedParameterException"),
                response.getBody());
    }
}
