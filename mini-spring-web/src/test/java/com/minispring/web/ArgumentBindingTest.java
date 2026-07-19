package com.minispring.web;

import com.minispring.context.BeanFactory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Day 11 — 인자 바인딩 검증 (= Day 11 완료 기준).
 */
class ArgumentBindingTest {

    private final DispatcherServlet dispatcher = new DispatcherServlet(
            new HandlerMapping(new BeanFactory("com.minispring.web.binding")));

    private HttpResponse get(String path) {
        return dispatcher.dispatch(HttpRequest.of(HttpMethod.GET, path));
    }

    private HttpResponse get(String path, String query) {
        return dispatcher.dispatch(HttpRequest.of(HttpMethod.GET, path, query));
    }

    // --- @PathVariable ---

    @Test
    @DisplayName("경로 변수가 타입 변환되어 바인딩된다")
    void 경로_변수_바인딩() {
        assertEquals("user:42:Long", get("/users/42").getBody());
    }

    @Test
    @DisplayName("경로 변수 이름을 명시할 수 있다")
    void 경로_변수_이름_지정() {
        assertEquals("post:abc", get("/posts/abc").getBody());
    }

    @Test
    @DisplayName("경로 변수가 여러 개여도 순서대로 바인딩된다")
    void 경로_변수_여러_개() {
        assertEquals("7/99", get("/users/7/posts/99").getBody());
    }

    @Test
    @DisplayName("경로 변수를 타입 변환할 수 없으면 400")
    void 경로_변수_변환_실패() {
        HttpResponse response = get("/users/abc");

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatus());
        assertTrue(response.getBody().contains("Long"), response.getBody());
    }

    @Test
    @DisplayName("패턴에 없는 변수 이름을 참조하면 500 — 클라이언트가 아니라 개발자 잘못")
    void 잘못된_변수_이름은_500() {
        HttpResponse response = get("/broken/1");

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatus());
    }

    // --- @RequestParam ---

    @Test
    @DisplayName("쿼리 파라미터가 바인딩된다")
    void 쿼리_파라미터_바인딩() {
        assertEquals("q=spring", get("/search", "q=spring").getBody());
    }

    @Test
    @DisplayName("필수 파라미터가 없으면 400")
    void 필수_파라미터_누락() {
        HttpResponse response = get("/search");

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatus());
        assertTrue(response.getBody().contains("q"), response.getBody());
    }

    @Test
    @DisplayName("defaultValue가 적용되고 타입 변환도 거친다")
    void 기본값_적용() {
        assertEquals("10:true", get("/page").getBody());
        assertEquals("50:true", get("/page", "size=50").getBody());
        assertEquals("10:false", get("/page", "asc=false").getBody());
    }

    @Test
    @DisplayName("required=false면 값이 없을 때 null")
    void 선택적_파라미터() {
        assertEquals("note=null", get("/optional").getBody());
        assertEquals("note=hi", get("/optional", "note=hi").getBody());
    }

    @Test
    @DisplayName("enum도 변환된다 (대소문자 무관)")
    void enum_변환() {
        assertEquals("level=HIGH", get("/level", "level=high").getBody());
        assertEquals(HttpStatus.BAD_REQUEST, get("/level", "level=없음").getStatus());
    }

    @Test
    @DisplayName("boolean은 true/false만 받는다 — 오타가 조용히 false가 되지 않는다")
    void boolean_엄격_변환() {
        // Boolean.parseBoolean("yes")는 false를 돌려준다. 그러면 오타가 기본값처럼 동작한다.
        assertEquals(HttpStatus.BAD_REQUEST, get("/page", "asc=yes").getStatus());
    }

    // --- 조합 / 인코딩 ---

    @Test
    @DisplayName("경로 변수와 쿼리 파라미터를 함께 받는다")
    void 경로_변수와_쿼리_조합() {
        assertEquals("김민규님(3) 안녕하세요",
                get("/users/3/greet", "name=%EA%B9%80%EB%AF%BC%EA%B7%9C").getBody());
    }

    @Test
    @DisplayName("퍼센트 인코딩된 한글 쿼리 파라미터가 디코딩된다 — Phase 1의 함정 재회")
    void 한글_쿼리_파라미터() {
        // Phase 1 Day 3에서 클래스패스 URL 디코딩을 빠뜨려 스캔이 조용히 실패했다.
        // 같은 함정이 여기서 다시 나온다.
        assertEquals("q=스프링", get("/search", "q=%EC%8A%A4%ED%94%84%EB%A7%81").getBody());
    }

    @Test
    @DisplayName("퍼센트 인코딩된 한글 경로 변수가 디코딩된다")
    void 한글_경로_변수() {
        assertEquals("post:스프링", get("/posts/%EC%8A%A4%ED%94%84%EB%A7%81").getBody());
    }

    @Test
    @DisplayName("쿼리에서는 +가 공백이지만 경로에서는 더하기 기호다")
    void 플러스_기호_해석이_자리마다_다르다() {
        // 쿼리 문자열은 form-urlencoded 규칙 → '+'는 공백
        assertEquals("q=a b", get("/search", "q=a+b").getBody());

        // 경로 세그먼트에서는 '+'가 리터럴 → 그대로 유지되어야 한다
        assertEquals("post:a+b", get("/posts/a+b").getBody());
    }
}
