package com.minispring.web;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 인자 리졸버가 값을 꺼내 쓰는 재료 묶음 — 요청 + 경로 변수 + 파싱된 쿼리 파라미터.
 *
 * <p>{@link HttpRequest}만으로는 부족하다. 경로 변수는 <b>어떤 패턴에 매칭됐는지</b>에
 * 따라 달라지므로 요청 자체에는 들어 있을 수 없다. 그 둘을 여기서 합쳐 리졸버에 넘긴다.
 */
public final class RequestContext {

    private final HttpRequest request;
    private final Map<String, String> pathVariables;
    private final Map<String, List<String>> queryParameters;

    public RequestContext(HttpRequest request, Map<String, String> rawPathVariables) {
        this.request = request;
        this.queryParameters = QueryStringParser.parse(request.getRawQuery());

        // 경로 변수는 매칭 시점에는 인코딩된 상태다. 여기서 디코딩한다.
        // 정규식으로 세그먼트를 자른 뒤에 디코딩하는 순서가 중요하다 —
        // 먼저 디코딩하면 값 안의 %2F가 '/'가 되어 세그먼트 경계가 무너진다.
        Map<String, String> decoded = new LinkedHashMap<>();
        rawPathVariables.forEach((name, value) ->
                decoded.put(name, QueryStringParser.decodePathSegment(value)));
        this.pathVariables = Collections.unmodifiableMap(decoded);
    }

    public HttpRequest getRequest() {
        return request;
    }

    public Map<String, String> getPathVariables() {
        return pathVariables;
    }

    public Optional<String> getPathVariable(String name) {
        return Optional.ofNullable(pathVariables.get(name));
    }

    /** 같은 이름의 값이 여럿이면 <b>첫 번째</b>를 준다. */
    public Optional<String> getQueryParameter(String name) {
        List<String> values = queryParameters.get(name);
        return values == null || values.isEmpty() ? Optional.empty() : Optional.of(values.get(0));
    }

    public Map<String, List<String>> getQueryParameters() {
        return queryParameters;
    }
}
