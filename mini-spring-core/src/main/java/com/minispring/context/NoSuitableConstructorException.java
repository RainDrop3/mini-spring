package com.minispring.context;

/**
 * 빈을 만들 생성자를 하나로 특정할 수 없을 때.
 * <p>
 * 두 방향의 실패가 모두 여기로 온다 — 후보가 <b>너무 많거나</b>(@Autowired 중복),
 * <b>하나도 없거나</b>(생성자가 여럿인데 기본 생성자가 없음). 어느 쪽이든
 * 컨테이너가 임의로 고를 수는 없으므로, 추측하는 대신 개발자에게 되묻는다.
 */
public class NoSuitableConstructorException extends BeansException {

    public NoSuitableConstructorException(Class<?> beanClass, String reason) {
        super("빈 생성자를 특정할 수 없습니다: " + beanClass.getName() + " — " + reason);
    }
}
