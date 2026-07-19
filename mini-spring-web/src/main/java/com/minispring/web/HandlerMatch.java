package com.minispring.web;

import java.util.Map;

/**
 * 매핑 조회 결과 — 호출할 핸들러와, 경로에서 뽑아낸 변수들.
 * <p>
 * 경로 변수는 <b>매칭하는 순간에만</b> 알 수 있다. {@code /users/{id}} 패턴은
 * "id라는 변수가 있다"까지만 알고, 값 {@code 42}는 실제 경로 {@code /users/42}와
 * 대조해야 나온다. 그래서 핸들러와 함께 묶어 돌려준다.
 */
public final class HandlerMatch {

    private final HandlerMethod handlerMethod;
    private final Map<String, String> pathVariables;

    public HandlerMatch(HandlerMethod handlerMethod, Map<String, String> pathVariables) {
        this.handlerMethod = handlerMethod;
        this.pathVariables = pathVariables;
    }

    public HandlerMethod getHandlerMethod() {
        return handlerMethod;
    }

    /** 경로 변수 이름 → 값 (아직 URL 디코딩 전. Day 11의 인자 리졸버가 처리한다) */
    public Map<String, String> getPathVariables() {
        return pathVariables;
    }

    @Override
    public String toString() {
        return handlerMethod + " " + pathVariables;
    }
}
