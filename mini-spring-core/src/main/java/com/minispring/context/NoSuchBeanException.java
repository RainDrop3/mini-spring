package com.minispring.context;

/**
 * 요청한 빈이 컨테이너에 없을 때.
 * Spring의 {@code NoSuchBeanDefinitionException}에 대응.
 */
public class NoSuchBeanException extends BeansException {

    public NoSuchBeanException(Class<?> requiredType) {
        super("해당 타입의 빈을 찾을 수 없습니다: " + requiredType.getName()
                + " (@Component가 붙어 있고 스캔 대상 패키지에 있는지 확인하세요)");
    }

    public NoSuchBeanException(Class<?> requiredType, String beanName) {
        super("'" + beanName + "' 이름의 " + requiredType.getName() + " 타입 빈을 찾을 수 없습니다"
                + " (빈 이름은 @Component(\"...\")의 값이거나, 없으면 클래스 이름의 첫 글자를"
                + " 소문자로 바꾼 것입니다)");
    }
}
