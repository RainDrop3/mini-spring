package com.minispring.web;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Day 11 — 쿼리 문자열 파싱 검증.
 */
class QueryStringParserTest {

    @Test
    @DisplayName("이름=값 쌍을 파싱한다")
    void 기본_파싱() {
        Map<String, List<String>> parsed = QueryStringParser.parse("name=kim&age=20");

        assertEquals(List.of("kim"), parsed.get("name"));
        assertEquals(List.of("20"), parsed.get("age"));
    }

    @Test
    @DisplayName("같은 이름이 여러 번 오면 순서대로 쌓인다")
    void 다중_값() {
        assertEquals(List.of("a", "b"), QueryStringParser.parse("tags=a&tags=b").get("tags"));
    }

    @Test
    @DisplayName("빈 쿼리는 빈 맵")
    void 빈_쿼리() {
        assertTrue(QueryStringParser.parse(null).isEmpty());
        assertTrue(QueryStringParser.parse("").isEmpty());
        assertTrue(QueryStringParser.parse("   ").isEmpty());
    }

    @Test
    @DisplayName("'='가 없는 키는 빈 문자열 값을 갖는다")
    void 값_없는_키() {
        assertEquals(List.of(""), QueryStringParser.parse("flag").get("flag"));
        assertEquals(List.of(""), QueryStringParser.parse("q=").get("q"));
    }

    @Test
    @DisplayName("퍼센트 인코딩을 디코딩한다")
    void 인코딩_디코딩() {
        assertEquals(List.of("스프링"),
                QueryStringParser.parse("q=%EC%8A%A4%ED%94%84%EB%A7%81").get("q"));

        // 이름 쪽도 인코딩될 수 있다.
        assertEquals(List.of("1"), QueryStringParser.parse("%ED%82%A4=1").get("키"));
    }

    @Test
    @DisplayName("값에 '='가 들어 있어도 첫 번째 '='에서만 자른다")
    void 값에_등호가_있는_경우() {
        // base64 값 등이 '='로 끝나는 경우가 흔하다.
        assertEquals(List.of("a=b=c"), QueryStringParser.parse("data=a=b=c").get("data"));
    }

    @Test
    @DisplayName("쿼리에서 +는 공백, 경로에서 +는 더하기 기호")
    void 플러스_해석() {
        assertEquals(List.of("a b"), QueryStringParser.parse("q=a+b").get("q"));
        assertEquals("a+b", QueryStringParser.decodePathSegment("a+b"));
        assertEquals("a b", QueryStringParser.decodePathSegment("a%20b"));
    }

    @Test
    @DisplayName("깨진 인코딩은 요청 전체를 실패시키지 않고 원본을 유지한다")
    void 깨진_인코딩() {
        assertEquals(List.of("%ZZ"), QueryStringParser.parse("q=%ZZ").get("q"));
    }
}
