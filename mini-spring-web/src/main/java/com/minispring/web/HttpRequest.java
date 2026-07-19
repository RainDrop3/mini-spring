package com.minispring.web;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * 프레임워크 안에서 쓰는 요청 표현.
 *
 * <p><b>왜 {@code com.sun.net.httpserver.HttpExchange}를 그대로 쓰지 않는가?</b>
 * 프레임워크 코드가 특정 HTTP 구현에 묶이면 기반 기술을 바꿀 때 전부 고쳐야 한다.
 * 한 겹 감싸두면 {@link DispatcherServlet}는 "요청"이라는 개념만 알면 되고,
 * 어댑터({@link WebServer})만 실제 구현을 안다.
 * Spring이 {@code HttpServletRequest}를 곳곳에 노출하지 않고 추상화를 두는 것과 같은 판단.
 *
 * <p>덤으로 <b>테스트가 쉬워진다</b> — 서버를 띄우지 않고도 요청 객체를 만들어
 * 디스패처를 직접 호출할 수 있다.
 */
public final class HttpRequest {

    private final HttpMethod method;
    private final String path;
    private final String rawQuery;
    private final Map<String, List<String>> headers;
    private final String body;

    public HttpRequest(HttpMethod method, String path, String rawQuery,
                       Map<String, List<String>> headers, String body) {
        this.method = method;
        this.path = path;
        this.rawQuery = rawQuery;
        this.headers = headers == null ? Map.of() : Collections.unmodifiableMap(headers);
        this.body = body == null ? "" : body;
    }

    /** 테스트에서 쓰기 좋은 최소 생성자. */
    public static HttpRequest of(HttpMethod method, String path) {
        return new HttpRequest(method, path, null, Map.of(), "");
    }

    /** 쿼리 문자열까지 지정. {@code "name=kim&age=20"} 형태(‘?’ 제외). */
    public static HttpRequest of(HttpMethod method, String path, String rawQuery) {
        return new HttpRequest(method, path, rawQuery, Map.of(), "");
    }

    public HttpMethod getMethod() {
        return method;
    }

    public String getPath() {
        return path;
    }

    /** 아직 파싱하지 않은 쿼리 문자열. 파싱·URL 디코딩은 Day 11의 인자 리졸버가 한다. */
    public String getRawQuery() {
        return rawQuery;
    }

    public Map<String, List<String>> getHeaders() {
        return headers;
    }

    public String getBody() {
        return body;
    }

    @Override
    public String toString() {
        return method + " " + path + (rawQuery == null ? "" : "?" + rawQuery);
    }
}
