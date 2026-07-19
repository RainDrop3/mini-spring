package com.minispring.web.resolver;

import com.minispring.web.MissingParameterException;
import com.minispring.web.RequestContext;
import com.minispring.web.TypeConverter;
import com.minispring.web.annotation.RequestParam;

import java.lang.reflect.Parameter;
import java.util.Optional;

/**
 * {@code @RequestParam}이 붙은 파라미터를 쿼리 문자열 값으로 채운다.
 *
 * <p>해소 순서: 요청에 값이 있으면 그것 → 없으면 {@code defaultValue} →
 * 그것도 없는데 {@code required}면 400 → 아니면 {@code null}.
 */
public class RequestParamArgumentResolver implements HandlerMethodArgumentResolver {

    @Override
    public boolean supports(Parameter parameter) {
        return parameter.isAnnotationPresent(RequestParam.class);
    }

    @Override
    public Object resolve(Parameter parameter, RequestContext context) {
        RequestParam annotation = parameter.getAnnotation(RequestParam.class);
        String name = annotation.value().isEmpty() ? parameter.getName() : annotation.value();

        Optional<String> value = context.getQueryParameter(name);
        if (value.isPresent()) {
            return TypeConverter.convert(value.get(), parameter.getType(), name);
        }

        if (!RequestParam.NO_DEFAULT.equals(annotation.defaultValue())) {
            return TypeConverter.convert(annotation.defaultValue(), parameter.getType(), name);
        }

        if (annotation.required()) {
            throw new MissingParameterException("쿼리 파라미터", name);
        }

        if (parameter.getType().isPrimitive()) {
            // int에 null을 넣을 수는 없다. 조용히 0으로 만들면 "안 보냈다"와
            // "0을 보냈다"가 구분되지 않으므로, 선언 자체가 잘못됐다고 알린다.
            throw new IllegalStateException("required=false인 파라미터는 원시 타입일 수 없습니다: "
                    + parameter.getType().getSimpleName() + " " + name
                    + " (Integer 같은 래퍼 타입을 쓰거나 defaultValue를 지정하세요)");
        }
        return null;
    }
}
