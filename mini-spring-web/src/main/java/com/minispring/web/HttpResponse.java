package com.minispring.web;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 프레임워크 안에서 쓰는 응답 표현.
 *
 * <p>핸들러는 보통 {@code String}이나 객체를 돌려주고 디스패처가 200으로 감싼다.
 * 상태 코드나 헤더를 직접 정하고 싶을 때만 이 타입을 반환하면 된다 —
 * <b>흔한 경우는 짧게, 드문 경우는 가능하게.</b> Spring의 {@code ResponseEntity}와 같은 자리.
 */
public final class HttpResponse {

    /** 문자열 응답의 기본값. */
    public static final String TEXT_PLAIN = "text/plain; charset=utf-8";

    /** 객체를 JSON으로 직렬화한 응답. */
    public static final String APPLICATION_JSON = "application/json; charset=utf-8";

    private final HttpStatus status;
    private final String body;
    private final String contentType;
    private final Map<String, String> headers;

    private HttpResponse(HttpStatus status, String body, String contentType,
                         Map<String, String> headers) {
        this.status = status;
        this.body = body == null ? "" : body;
        this.contentType = contentType;
        this.headers = headers;
    }

    public static HttpResponse ok(String body) {
        return of(HttpStatus.OK, body);
    }

    public static HttpResponse of(HttpStatus status, String body) {
        return new HttpResponse(status, body, TEXT_PLAIN, new LinkedHashMap<>());
    }

    /** 객체를 JSON으로 직렬화한 응답. Content-Type이 {@code application/json}이 된다. */
    public static HttpResponse json(HttpStatus status, Object value) {
        return new HttpResponse(status, JsonSerializer.toJson(value),
                APPLICATION_JSON, new LinkedHashMap<>());
    }

    /** 헤더를 덧붙인 새 응답. */
    public HttpResponse withHeader(String name, String value) {
        Map<String, String> merged = new LinkedHashMap<>(headers);
        merged.put(name, value);
        return new HttpResponse(status, body, contentType, merged);
    }

    /** Content-Type을 바꾼 새 응답. */
    public HttpResponse withContentType(String contentType) {
        return new HttpResponse(status, body, contentType, new LinkedHashMap<>(headers));
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getBody() {
        return body;
    }

    public String getContentType() {
        return contentType;
    }

    public Map<String, String> getHeaders() {
        return Map.copyOf(headers);
    }

    @Override
    public String toString() {
        return status.getCode() + " " + status.getReason() + " [" + body + "]";
    }
}
