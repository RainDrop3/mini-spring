package com.minispring.context;

import java.util.Collection;
import java.util.stream.Collectors;

/**
 * 요청한 타입에 해당하는 빈이 둘 이상이라 하나를 고를 수 없을 때.
 * Spring의 {@code NoUniqueBeanDefinitionException}에 대응.
 * <p>
 * 인터페이스 타입으로 조회할 때 구현체가 여럿이면 발생한다.
 * {@code @Primary}나 {@code @Qualifier}로 해소할 수 있다.
 */
public class NoUniqueBeanException extends BeansException {

    public NoUniqueBeanException(Class<?> requiredType, Collection<Class<?>> candidates) {
        this(requiredType, candidates,
                "@Primary로 기본값을 정하거나 @Qualifier로 이름을 지목하세요.");
    }

    public NoUniqueBeanException(Class<?> requiredType, Collection<Class<?>> candidates,
                                 String hint) {
        super("타입에 해당하는 빈이 " + candidates.size() + "개라 하나로 특정할 수 없습니다: "
                + requiredType.getName() + " → "
                + candidates.stream().map(Class::getName).collect(Collectors.joining(", "))
                + " — " + hint);
    }
}
