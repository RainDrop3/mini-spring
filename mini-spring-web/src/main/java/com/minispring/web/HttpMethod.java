package com.minispring.web;

import java.util.Locale;
import java.util.Optional;

/**
 * HTTP 요청 메서드.
 * <p>
 * 문자열 대신 enum으로 두면 오타가 컴파일 단계에서 걸리고, 매핑 테이블의 키로 쓸 때
 * 대소문자 정규화를 한 곳(여기)에서만 신경 쓰면 된다.
 */
public enum HttpMethod {

    GET, POST, PUT, PATCH, DELETE, HEAD, OPTIONS;

    /**
     * 요청 라인의 메서드 문자열을 enum으로. 모르는 메서드면 비어 있는 값.
     * <p>
     * HTTP 메서드는 대문자가 표준이지만, 들어오는 값을 신뢰하지 않고 정규화한다.
     */
    public static Optional<HttpMethod> parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.of(valueOf(raw.trim().toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
