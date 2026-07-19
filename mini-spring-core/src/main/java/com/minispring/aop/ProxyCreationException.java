package com.minispring.aop;

import com.minispring.context.BeansException;

/**
 * 부가기능을 적용해야 하는데 프록시를 만들 수 없을 때.
 *
 * <p>JDK 동적 프록시는 인터페이스 기반이라 인터페이스가 없는 클래스는 감쌀 수 없다.
 * 조용히 원본을 돌려주면 <b>어노테이션을 붙였는데 아무 일도 일어나지 않는</b> 상황이 되고,
 * 개발자는 "왜 로그가 안 찍히지"를 한참 찾게 된다. 그래서 기동 시점에 알린다.
 */
public class ProxyCreationException extends BeansException {

    public ProxyCreationException(Class<?> beanClass) {
        super("@LogExecutionTime을 적용할 수 없습니다: " + beanClass.getName()
                + " — JDK 동적 프록시는 인터페이스 기반이므로 이 클래스는 인터페이스를"
                + " 하나 이상 구현해야 합니다."
                + " (실제 Spring은 이 경우 CGLIB로 클래스 프록시를 만듭니다)");
    }
}
