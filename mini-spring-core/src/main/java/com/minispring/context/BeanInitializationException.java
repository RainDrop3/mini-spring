package com.minispring.context;

/**
 * 빈은 만들어졌지만 초기화 콜백({@code @PostConstruct}) 단계에서 실패했을 때.
 *
 * <p>생성 실패와 구분하는 이유: "객체를 못 만들었다"와 "만들었는데 준비에 실패했다"는
 * 원인을 찾는 자리가 다르다. 전자는 생성자·의존성, 후자는 콜백 메서드 안이다.
 */
public class BeanInitializationException extends BeansException {

    public BeanInitializationException(Class<?> beanClass, String methodName, Throwable cause) {
        super("초기화 콜백이 실패했습니다: " + beanClass.getName() + "#" + methodName, cause);
    }

    public BeanInitializationException(Class<?> beanClass, String reason) {
        super("초기화 콜백을 사용할 수 없습니다: " + beanClass.getName() + " — " + reason);
    }
}
