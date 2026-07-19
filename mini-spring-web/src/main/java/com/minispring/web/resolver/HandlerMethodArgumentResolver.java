package com.minispring.web.resolver;

import com.minispring.web.RequestContext;

import java.lang.reflect.Parameter;

/**
 * 핸들러 메서드의 파라미터 하나를 무엇으로 채울지 아는 전략.
 *
 * <p><b>왜 인터페이스 목록으로 두는가</b>: 새 바인딩 방식({@code @RequestHeader},
 * {@code @CookieValue}, 바디 역직렬화…)을 추가할 때 디스패처를 고치지 않아도 된다.
 * Spring이 이 인터페이스의 구현을 25개 넘게 갖고도 코어가 안정적인 이유이고,
 * Phase 2에서 {@code ConstructorResolver}를 떼어낸 것과 같은 발상이다.
 *
 * <p>Spring에도 같은 이름의 인터페이스가 있다.
 */
public interface HandlerMethodArgumentResolver {

    /** 이 파라미터를 내가 처리할 수 있는가. */
    boolean supports(Parameter parameter);

    /** 파라미터에 넣을 값을 만든다. */
    Object resolve(Parameter parameter, RequestContext context);
}
