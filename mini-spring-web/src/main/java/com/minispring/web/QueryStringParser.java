package com.minispring.web;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * {@code name=kim&tags=a&tags=b} 형태의 쿼리 문자열을 파싱한다.
 *
 * <h2>퍼센트 인코딩 — Phase 1에서 만난 함정의 재회</h2>
 * Phase 1 Day 3에서 클래스패스 URL의 한글이 {@code %EA%B3%84...}로 인코딩되어 있어
 * {@code URLDecoder}를 빠뜨리면 스캔 결과가 조용히 비어버렸다.
 * <b>같은 함정이 쿼리 문자열에서 다시 나온다.</b> 이번에는 미리 알고 있으니 테스트부터 썼다.
 *
 * <h2>경로와 쿼리의 디코딩 규칙은 다르다</h2>
 * 쿼리 문자열은 {@code application/x-www-form-urlencoded} 규칙을 따라
 * <b>{@code +}가 공백</b>을 뜻한다. 반면 경로 세그먼트에서 {@code +}는 그냥 더하기 기호다.
 * 그래서 {@link #decodePathSegment}를 따로 둔다 — 같은 "URL 디코딩"이라도 자리에 따라 다르다.
 */
public final class QueryStringParser {

    private QueryStringParser() {
    }

    /**
     * @param rawQuery {@code ?}를 제외한 쿼리 문자열. null이거나 비어 있으면 빈 맵
     * @return 이름 → 값 목록(디코딩됨). 같은 이름이 여러 번 오면 순서대로 쌓인다
     */
    public static Map<String, List<String>> parse(String rawQuery) {
        if (rawQuery == null || rawQuery.isBlank()) {
            return Map.of();
        }

        Map<String, List<String>> parameters = new LinkedHashMap<>();
        for (String pair : rawQuery.split("&")) {
            if (pair.isEmpty()) {
                continue;
            }

            int separator = pair.indexOf('=');
            // "flag"처럼 '='가 없는 경우도 유효하다 — 값이 빈 문자열인 파라미터로 취급한다.
            String name = separator < 0 ? pair : pair.substring(0, separator);
            String value = separator < 0 ? "" : pair.substring(separator + 1);

            parameters.computeIfAbsent(decodeQueryPart(name), key -> new ArrayList<>())
                    .add(decodeQueryPart(value));
        }
        return Collections.unmodifiableMap(parameters);
    }

    /** 쿼리 문자열용 디코딩 — {@code +}를 공백으로 해석한다. */
    private static String decodeQueryPart(String value) {
        try {
            return URLDecoder.decode(value, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            // 깨진 인코딩(%ZZ 등)은 원본을 그대로 둔다. 요청 전체를 실패시킬 만한 일은 아니다.
            return value;
        }
    }

    /**
     * 경로 세그먼트용 디코딩 — {@code +}는 <b>공백이 아니라</b> 더하기 기호다.
     * <p>
     * {@code URLDecoder}는 폼 인코딩 규칙이라 {@code +}를 공백으로 바꾸므로,
     * 먼저 {@code +}를 퍼센트 표기로 바꿔 그 해석을 막는다.
     */
    public static String decodePathSegment(String value) {
        try {
            return URLDecoder.decode(value.replace("+", "%2B"), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            return value;
        }
    }
}
