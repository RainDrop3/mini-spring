package com.minispring.context;

/**
 * 요청한 타입의 빈이 컨테이너에 없을 때.
 * Spring의 {@code NoSuchBeanDefinitionException}에 대응.
 */
public class NoSuchBeanException extends BeansException {

    public NoSuchBeanException(Class<?> requiredType) {
        super("해당 타입의 빈을 찾을 수 없습니다: " + requiredType.getName()
                + " (@Component가 붙어 있고 스캔 대상 패키지에 있는지 확인하세요)");
    }
}
