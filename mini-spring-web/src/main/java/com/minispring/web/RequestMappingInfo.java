package com.minispring.web;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * "어떤 요청을 받을 것인가"의 조건 — 경로 패턴 + 허용 HTTP 메서드.
 *
 * <p>Spring에도 같은 이름의 클래스가 있고 역할도 같다. 다만 실제 Spring은 여기에
 * 헤더·파라미터·컨슘/프로듀스 미디어타입 조건까지 담는다. 요청을 거르는 축이 여럿인 것.
 */
public final class RequestMappingInfo {

    private final PathPattern pattern;
    private final Set<HttpMethod> methods;

    private RequestMappingInfo(PathPattern pattern, Set<HttpMethod> methods) {
        this.pattern = pattern;
        this.methods = methods;
    }

    /**
     * @param methods 비어 있으면 <b>모든 메서드 허용</b>으로 해석한다
     */
    public static RequestMappingInfo of(String pathPattern, HttpMethod... methods) {
        Set<HttpMethod> allowed = (methods == null || methods.length == 0)
                ? EnumSet.allOf(HttpMethod.class)
                : EnumSet.copyOf(Set.of(methods));

        return new RequestMappingInfo(PathPattern.parse(pathPattern),
                Collections.unmodifiableSet(allowed));
    }

    public boolean allows(HttpMethod method) {
        return methods.contains(method);
    }

    /** 이 매핑과 겹치는 메서드가 하나라도 있는가 — 중복 등록 판정에 쓴다. */
    public boolean overlaps(RequestMappingInfo other) {
        if (!pattern.equals(other.pattern)) {
            return false;
        }
        return methods.stream().anyMatch(other.methods::contains);
    }

    public PathPattern getPattern() {
        return pattern;
    }

    public Set<HttpMethod> getMethods() {
        return methods;
    }

    @Override
    public String toString() {
        return methods.size() == HttpMethod.values().length
                ? "ALL " + pattern
                : methods + " " + pattern;
    }
}
