package com.minispring.context;

/**
 * 빈은 만들 수 있지만 <b>생성자 파라미터를 채울 수 없을 때</b>.
 * Spring의 {@code UnsatisfiedDependencyException}에 대응.
 *
 * <p>원인 예외({@link NoSuchBeanException} 등)를 그대로 던지면 "MemberRepository 빈이 없다"만
 * 알 수 있다. 정작 알아야 할 것은 <b>누가 그것을 필요로 했는가</b>다. 그래서 한 겹 감싸
 * "어느 빈의 몇 번째 파라미터에서" 실패했는지를 붙인다.
 */
public class UnsatisfiedDependencyException extends BeansException {

    public UnsatisfiedDependencyException(Class<?> beanClass, int parameterIndex,
                                          Class<?> parameterType, BeansException cause) {
        super(beanClass.getName() + "의 의존성을 주입할 수 없습니다"
                + " (생성자 " + parameterIndex + "번 파라미터: " + parameterType.getName() + ")"
                + " — " + cause.getMessage(), cause);
    }
}
