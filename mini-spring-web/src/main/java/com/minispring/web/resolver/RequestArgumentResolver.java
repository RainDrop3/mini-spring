package com.minispring.web.resolver;

import com.minispring.web.HttpRequest;
import com.minispring.web.RequestContext;

import java.lang.reflect.Parameter;

/** 요청 객체 자체를 받고 싶을 때. 어노테이션 없이 타입만 보고 판단한다. */
public class RequestArgumentResolver implements HandlerMethodArgumentResolver {

    @Override
    public boolean supports(Parameter parameter) {
        return parameter.getType() == HttpRequest.class
                || parameter.getType() == RequestContext.class;
    }

    @Override
    public Object resolve(Parameter parameter, RequestContext context) {
        return parameter.getType() == RequestContext.class ? context : context.getRequest();
    }
}
