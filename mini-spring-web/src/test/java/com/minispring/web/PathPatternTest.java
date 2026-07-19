package com.minispring.web;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Day 9 — 경로 패턴 매칭 검증.
 */
class PathPatternTest {

    @Test
    @DisplayName("정적 경로는 정확히 일치할 때만 매칭된다")
    void 정적_경로() {
        PathPattern pattern = PathPattern.parse("/hello");

        assertTrue(pattern.isStatic());
        assertEquals(Map.of(), pattern.match("/hello").orElseThrow());
        assertTrue(pattern.match("/hello/world").isEmpty());
        assertTrue(pattern.match("/hell").isEmpty());
    }

    @Test
    @DisplayName("경로 변수를 뽑아낸다")
    void 경로_변수_추출() {
        PathPattern pattern = PathPattern.parse("/users/{id}");

        assertFalse(pattern.isStatic());
        assertEquals(List.of("id"), pattern.getVariableNames());
        assertEquals(Map.of("id", "42"), pattern.match("/users/42").orElseThrow());
    }

    @Test
    @DisplayName("경로 변수는 한 세그먼트만 차지한다")
    void 변수는_슬래시를_넘지_않는다() {
        PathPattern pattern = PathPattern.parse("/users/{id}");

        // (.+)로 짰다면 id="1/posts"로 잘못 매칭됐을 것이다.
        assertTrue(pattern.match("/users/1/posts").isEmpty());
    }

    @Test
    @DisplayName("변수가 여러 개여도 순서대로 매핑된다")
    void 변수_여러_개() {
        PathPattern pattern = PathPattern.parse("/users/{userId}/posts/{postId}");

        Map<String, String> variables = pattern.match("/users/7/posts/99").orElseThrow();

        assertEquals("7", variables.get("userId"));
        assertEquals("99", variables.get("postId"));
    }

    @Test
    @DisplayName("경로의 정규식 메타문자는 리터럴로 취급된다")
    void 메타문자는_이스케이프된다() {
        // quote 하지 않으면 '.'이 임의의 한 글자가 되어 /a-b도 매칭됐을 것이다.
        PathPattern pattern = PathPattern.parse("/files/a.b");

        assertTrue(pattern.match("/files/a.b").isPresent());
        assertTrue(pattern.match("/files/axb").isEmpty());
    }

    @Test
    @DisplayName("잘못된 패턴은 파싱 시점에 거부한다")
    void 잘못된_패턴() {
        assertThrows(IllegalArgumentException.class, () -> PathPattern.parse(""));
        assertThrows(IllegalArgumentException.class, () -> PathPattern.parse(null));
        assertThrows(IllegalArgumentException.class, () -> PathPattern.parse("users/{id}"));

        // 같은 이름의 변수가 둘이면 어느 값을 담아야 할지 알 수 없다.
        assertThrows(IllegalArgumentException.class,
                () -> PathPattern.parse("/users/{id}/posts/{id}"));
    }

    @Test
    @DisplayName("빈 세그먼트는 매칭되지 않는다")
    void 빈_값은_매칭되지_않는다() {
        PathPattern pattern = PathPattern.parse("/users/{id}");

        // ([^/]+)의 +가 하는 일 — 값이 최소 한 글자는 있어야 한다.
        assertTrue(pattern.match("/users/").isEmpty());
    }
}
