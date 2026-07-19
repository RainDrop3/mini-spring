package com.minispring.web.resolver;

import com.minispring.web.RequestContext;
import com.minispring.web.TypeConverter;
import com.minispring.web.annotation.PathVariable;

import java.lang.reflect.Parameter;

/**
 * {@code @PathVariable}이 붙은 파라미터를 경로 변수로 채운다.
 */
public class PathVariableArgumentResolver implements HandlerMethodArgumentResolver {

    @Override
    public boolean supports(Parameter parameter) {
        return parameter.isAnnotationPresent(PathVariable.class);
    }

    @Override
    public Object resolve(Parameter parameter, RequestContext context) {
        PathVariable annotation = parameter.getAnnotation(PathVariable.class);
        String name = annotation.value().isEmpty() ? parameter.getName() : annotation.value();

        String value = context.getPathVariable(name).orElseThrow(() ->
                // 경로가 매칭되었는데 변수가 없다는 것은 클라이언트가 아니라
                // 개발자의 실수다 — 패턴에 없는 이름을 적었다는 뜻이므로 400이 아니라 500.
                new IllegalStateException("경로 패턴에 {" + name + "} 변수가 없습니다."
                        + " 사용 가능: " + context.getPathVariables().keySet()));

        return TypeConverter.convert(value, parameter.getType(), name);
    }
}
