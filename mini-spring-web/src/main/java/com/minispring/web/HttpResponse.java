package com.minispring.web;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 프레임워크 안에서 쓰는 응답 표현.
 *
 * <p>핸들러는 보통 {@code String}을 돌려주고 디스패처가 200으로 감싼다. 상태 코드나 헤더를
 * 직접 정하고 싶을 때만 이 타입을 반환하면 된다 — <b>흔한 경우는 짧게, 드문 경우는 가능하게.</b>
 * Spring의 {@code ResponseEntity}와 같은 자리.
 */
public final class HttpResponse {

    private final HttpStatus status;
    private final String body;
    private final Map<String, String> headers;

    private HttpResponse(HttpStatus status, String body, Map<String, String> headers) {
        this.status = status;
        this.body = body == null ? "" : body;
        this.headers = headers;
    }

    public static HttpResponse ok(String body) {
        return new HttpResponse(HttpStatus.OK, body, new LinkedHashMap<>());
    }

    public static HttpResponse of(HttpStatus status, String body) {
        return new HttpResponse(status, body, new LinkedHashMap<>());
    }

    /** 헤더를 덧붙인 새 응답. */
    public HttpResponse withHeader(String name, String value) {
        Map<String, String> merged = new LinkedHashMap<>(headers);
        merged.put(name, value);
        return new HttpResponse(status, body, merged);
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getBody() {
        return body;
    }

    public Map<String, String> getHeaders() {
        return Map.copyOf(headers);
    }

    @Override
    public String toString() {
        return status.getCode() + " " + status.getReason() + " [" + body + "]";
    }
}
