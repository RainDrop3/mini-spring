package com.minispring.web;

import java.lang.reflect.Parameter;

/**
 * 핸들러 메서드의 파라미터를 무엇으로 채워야 할지 알 수 없을 때.
 *
 * <p>사용자 요청의 문제가 아니라 <b>개발자가 프레임워크가 모르는 파라미터를 선언한</b> 것이므로
 * 400이 아니라 500이다. 조용히 {@code null}을 넣는 선택지도 있었지만,
 * 그러면 핸들러 안에서 뜬금없는 NPE가 나고 원인을 찾기 어려워진다.
 */
public class UnsupportedParameterException extends RuntimeException {

    public UnsupportedParameterException(Parameter parameter, HandlerMethod handlerMethod) {
        super("이 파라미터를 무엇으로 채워야 할지 알 수 없습니다: "
                + parameter.getType().getSimpleName() + " " + parameter.getName()
                + " (" + handlerMethod + ")");
    }
}
