package com.minispring.web;

import com.minispring.context.BeanFactory;
import com.minispring.web.annotation.Controller;
import com.minispring.web.annotation.RequestMapping;
import com.minispring.web.sample.GreetingController;
import com.minispring.web.sample.GreetingService;
import com.minispring.web.sample.HelloController;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Day 9 — 핸들러 매핑 검증.
 */
class HandlerMappingTest {

    private static final String SAMPLE_PACKAGE = "com.minispring.web.sample";

    private final BeanFactory factory = new BeanFactory(SAMPLE_PACKAGE);
    private final HandlerMapping mapping = new HandlerMapping(factory);

    @Test
    @DisplayName("@Controller는 @Component이므로 그냥 빈으로 등록된다")
    void 컨트롤러도_빈이다() {
        // Phase 2 Day 8의 메타 어노테이션 재귀 탐색이 수정 없이 @Controller를 인식한다.
        assertTrue(factory.getBeans().containsKey(HelloController.class));
        assertEquals(Set.of(HelloController.class, GreetingController.class),
                factory.getBeansWithAnnotation(Controller.class).keySet());
    }

    @Test
    @DisplayName("컨트롤러도 생성자 주입을 받는다")
    void 컨트롤러도_주입받는다() {
        GreetingController controller = factory.getBean(GreetingController.class);

        assertSame(factory.getBean(GreetingService.class), controller.getService());
    }

    @Test
    @DisplayName("@RequestMapping이 붙은 메서드만 매핑된다")
    void 매핑_등록() {
        // HelloController 6개 + GreetingController 1개.
        // getService()처럼 @RequestMapping이 없는 메서드는 등록되지 않는다.
        assertEquals(7, mapping.size());
    }

    @Test
    @DisplayName("경로와 메서드로 핸들러를 찾는다")
    void 핸들러_조회() {
        HandlerMatch match = mapping.find(HttpMethod.GET, "/hello").orElseThrow();

        assertEquals("hello", match.getHandlerMethod().getMethod().getName());
        assertEquals(Map.of(), match.getPathVariables());
    }

    @Test
    @DisplayName("경로 변수가 함께 나온다")
    void 경로_변수_조회() {
        HandlerMatch match = mapping.find(HttpMethod.GET, "/users/42").orElseThrow();

        assertEquals("findUser", match.getHandlerMethod().getMethod().getName());
        assertEquals("42", match.getPathVariables().get("id"));
    }

    @Test
    @DisplayName("정적 경로가 경로 변수 패턴을 이긴다 — 더 구체적인 것이 우선")
    void 정적_경로_우선() {
        // /users/me 는 /users/{id} 에도 매칭되지만, 정적 경로가 이겨야 한다.
        HandlerMatch match = mapping.find(HttpMethod.GET, "/users/me").orElseThrow();

        assertEquals("me", match.getHandlerMethod().getMethod().getName());
        assertTrue(match.getPathVariables().isEmpty());
    }

    @Test
    @DisplayName("HTTP 메서드가 다르면 매칭되지 않는다")
    void 메서드가_다르면_매칭되지_않는다() {
        assertTrue(mapping.find(HttpMethod.GET, "/orders").isPresent());
        assertTrue(mapping.find(HttpMethod.POST, "/orders").isPresent());
        assertTrue(mapping.find(HttpMethod.DELETE, "/orders").isEmpty());

        assertEquals("listOrders",
                mapping.find(HttpMethod.GET, "/orders").orElseThrow()
                        .getHandlerMethod().getMethod().getName());
        assertEquals("createOrder",
                mapping.find(HttpMethod.POST, "/orders").orElseThrow()
                        .getHandlerMethod().getMethod().getName());
    }

    @Test
    @DisplayName("method를 비워두면 모든 HTTP 메서드를 허용한다")
    void 메서드_미지정은_전부_허용() {
        assertTrue(mapping.find(HttpMethod.GET, "/hello").isPresent());
        assertTrue(mapping.find(HttpMethod.POST, "/hello").isPresent());
        assertTrue(mapping.find(HttpMethod.DELETE, "/hello").isPresent());
    }

    @Test
    @DisplayName("허용 메서드 목록으로 404와 405를 구분할 수 있다")
    void 허용_메서드_조회() {
        // 경로 자체가 없음 → 빈 집합 → 404
        assertTrue(mapping.findAllowedMethods("/없는경로").isEmpty());

        // 경로는 있는데 DELETE가 없음 → 405
        Set<HttpMethod> allowed = mapping.findAllowedMethods("/orders");
        assertEquals(Set.of(HttpMethod.GET, HttpMethod.POST), allowed);
    }

    @Test
    @DisplayName("같은 요청에 대한 매핑이 둘이면 기동 시점에 예외")
    void 중복_매핑은_예외() {
        BeanFactory duplicated = new BeanFactory(Set.of(DuplicateController.class));

        AmbiguousMappingException e = assertThrows(AmbiguousMappingException.class,
                () -> new HandlerMapping(duplicated));
        assertTrue(e.getMessage().contains("/duplicate"));
    }

    @Test
    @DisplayName("-parameters 옵션이 적용되어 파라미터 이름이 클래스 파일에 남는다")
    void 파라미터_이름이_보존된다() {
        // 자바 컴파일러는 기본적으로 파라미터 이름을 버리고 arg0, arg1로 바꾼다.
        // Day 11의 @RequestParam 이름 생략 바인딩이 이 옵션에 의존하므로 여기서 못 박아둔다.
        HandlerMethod handler = mapping.find(HttpMethod.GET, "/users/42")
                .orElseThrow().getHandlerMethod();

        assertEquals("id", handler.getMethod().getParameters()[0].getName(),
                "-parameters 컴파일 옵션이 빠지면 arg0이 된다");
    }

    @Test
    @DisplayName("HTTP 메서드 문자열은 대소문자 무관하게 파싱된다")
    void 메서드_파싱() {
        assertEquals(HttpMethod.GET, HttpMethod.parse("get").orElseThrow());
        assertEquals(HttpMethod.POST, HttpMethod.parse(" POST ").orElseThrow());
        assertTrue(HttpMethod.parse("BREW").isEmpty());
        assertTrue(HttpMethod.parse(null).isEmpty());
    }

    @Controller
    static class DuplicateController {
        @RequestMapping("/duplicate")
        public String first() {
            return "1";
        }

        @RequestMapping("/duplicate")
        public String second() {
            return "2";
        }
    }
}
