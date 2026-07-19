package com.minispring.web;

import com.minispring.context.BeanFactory;
import com.minispring.web.annotation.Controller;
import com.minispring.web.annotation.ExceptionHandler;
import com.minispring.web.annotation.RequestMapping;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Day 12 — 예외 처리 검증 (= M3 완료 기준).
 */
class ExceptionHandlingTest {

    private static final String PACKAGE = "com.minispring.web.exception";

    private final BeanFactory factory = new BeanFactory(PACKAGE);
    private final DispatcherHandler dispatcher = new DispatcherHandler(
            new HandlerMapping(factory), new ExceptionHandlerRegistry(factory));

    private HttpResponse get(String path) {
        return dispatcher.dispatch(HttpRequest.of(HttpMethod.GET, path));
    }

    private HttpResponse get(String path, String query) {
        return dispatcher.dispatch(HttpRequest.of(HttpMethod.GET, path, query));
    }

    @Test
    @DisplayName("정상 흐름은 그대로 200")
    void 정상_흐름() {
        HttpResponse response = get("/orders/5");

        assertEquals(HttpStatus.OK, response.getStatus());
        assertEquals("order:5", response.getBody());
    }

    @Test
    @DisplayName("@ExceptionHandler가 예외를 응답으로 바꾼다")
    void 예외를_응답으로_변환() {
        HttpResponse response = get("/orders/0");

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatus());
        assertEquals("잘못된 입력: 주문 번호는 양수여야 합니다: 0", response.getBody());
    }

    @Test
    @DisplayName("핸들러가 InvocationTargetException이 아니라 진짜 예외를 받는다")
    void 리플렉션_래핑이_벗겨진다() {
        // 벗기지 않았다면 @ExceptionHandler(IllegalArgumentException.class)가
        // 절대 매칭되지 않고 전부 500이 됐을 것이다.
        assertEquals(HttpStatus.BAD_REQUEST, get("/orders/0").getStatus());
        assertTrue(get("/orders/0").getBody().startsWith("잘못된 입력"));
    }

    @Test
    @DisplayName("가장 가까운 상위 타입 핸들러가 이긴다 — 더 구체적인 것이 우선")
    void 구체적인_타입이_우선() {
        // IllegalArgumentException은 RuntimeException의 자식이라 둘 다 매칭되지만
        // 상속 거리가 0인 IllegalArgumentException 핸들러가 이겨야 한다.
        assertEquals("잘못된 입력: 주문 번호는 양수여야 합니다: 0", get("/orders/0").getBody());

        // IllegalStateException은 전용 핸들러가 없으므로 RuntimeException 핸들러로 간다.
        assertEquals("런타임 오류: 아무도 못 잡는다", get("/explode").getBody());
    }

    @Test
    @DisplayName("@ResponseStatus가 없으면 예외 핸들러 응답은 500 — 실패를 성공으로 보고하지 않는다")
    void 상태_미지정_예외_핸들러는_500() {
        // handleRuntime에는 @ResponseStatus가 없다.
        // 실제 Spring은 이 경우 200을 주지만, 그러면 상태 지정을 깜빡했을 때
        // 클라이언트는 성공으로 받아들인다.
        HttpResponse response = get("/explode");

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatus());
        assertEquals("런타임 오류: 아무도 못 잡는다", response.getBody());
    }

    @Test
    @DisplayName("예외 핸들러도 예외 외의 인자를 받을 수 있다")
    void 예외_핸들러의_인자_바인딩() {
        HttpResponse response = get("/orders/9999");

        assertEquals(HttpStatus.NOT_FOUND, response.getStatus());
        assertEquals("없는 주문(9999) 요청 경로=/orders/9999", response.getBody());
    }

    @Test
    @DisplayName("바인딩 단계의 400도 @ExceptionHandler로 가로챌 수 있다")
    void 바인딩_예외도_처리된다() {
        HttpResponse response = get("/orders");

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatus());
        assertTrue(response.getBody().startsWith("파라미터를 확인하세요"), response.getBody());
    }

    @Test
    @DisplayName("예외 핸들러는 자기 컨트롤러 안에서만 적용된다")
    void 컨트롤러_범위() {
        // OtherController에는 핸들러가 없으므로 OrderController의 것이 적용되면 안 된다.
        HttpResponse response = get("/other/fail");

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatus());
        assertTrue(response.getBody().contains("IllegalArgumentException"), response.getBody());
        // 전역 적용이 필요하면 @ControllerAdvice가 필요하다 — 그래서 Spring에 그것이 있다.
    }

    @Test
    @DisplayName("같은 예외 타입에 핸들러가 둘이면 기동 시점에 예외")
    void 중복_핸들러는_기동_실패() {
        BeanFactory duplicated = new BeanFactory(Set.of(DuplicateHandlerController.class));

        AmbiguousExceptionHandlerException e = assertThrows(
                AmbiguousExceptionHandlerException.class,
                () -> new ExceptionHandlerRegistry(duplicated));
        assertTrue(e.getMessage().contains("IllegalArgumentException"));
    }

    @Test
    @DisplayName("예외 핸들러가 또 예외를 던지면 500 — 무한 위임하지 않는다")
    void 핸들러가_던지면_500() {
        BeanFactory broken = new BeanFactory(Set.of(BrokenHandlerController.class));
        DispatcherHandler brokenDispatcher = new DispatcherHandler(
                new HandlerMapping(broken), new ExceptionHandlerRegistry(broken));

        HttpResponse response = brokenDispatcher.dispatch(
                HttpRequest.of(HttpMethod.GET, "/broken"));

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatus());
        assertTrue(response.getBody().contains("핸들러도 실패"), response.getBody());
    }

    @Test
    @DisplayName("@ResponseStatus는 정상 핸들러에도 적용된다")
    void 정상_핸들러의_상태_지정() {
        BeanFactory created = new BeanFactory(Set.of(CreatedController.class));
        DispatcherHandler createdDispatcher = new DispatcherHandler(new HandlerMapping(created));

        assertEquals(HttpStatus.BAD_REQUEST,
                createdDispatcher.dispatch(HttpRequest.of(HttpMethod.GET, "/status")).getStatus());
    }

    // --- 픽스처 ---

    @Controller
    static class DuplicateHandlerController {
        @RequestMapping("/dup")
        public String go() {
            return "";
        }

        @ExceptionHandler(IllegalArgumentException.class)
        public String first(IllegalArgumentException e) {
            return "1";
        }

        @ExceptionHandler(IllegalArgumentException.class)
        public String second(IllegalArgumentException e) {
            return "2";
        }
    }

    @Controller
    static class BrokenHandlerController {
        @RequestMapping("/broken")
        public String go() {
            throw new IllegalArgumentException("원래 예외");
        }

        @ExceptionHandler(IllegalArgumentException.class)
        public String handle(IllegalArgumentException e) {
            throw new IllegalStateException("핸들러도 실패");
        }
    }

    @Controller
    static class CreatedController {
        @RequestMapping("/status")
        @com.minispring.web.annotation.ResponseStatus(HttpStatus.BAD_REQUEST)
        public String go() {
            return "상태 지정됨";
        }
    }
}
