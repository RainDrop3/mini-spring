package com.minispring.context;

import com.minispring.annotation.Primary;

/**
 * 빈의 <b>설계도</b>. "이 클래스로 빈을 하나 만들 예정"이라는 선언이며, 아직 인스턴스가 아니다.
 *
 * <p>인스턴스 생성보다 <b>정의 등록을 먼저</b> 끝내야 하는 이유가 이 클래스의 존재 이유다.
 * A가 B를 필요로 할 때 B가 아직 만들어지지 않았더라도 "B는 존재할 예정"임을 알 수 있어야
 * 재귀 생성을 시작할 수 있다. 정의가 없으면 순서에 의존하는 컨테이너가 된다.
 *
 * <p>실제 Spring에서 BeanDefinition은 훨씬 많은 것을 담는다(스코프, 지연 초기화 여부,
 * 팩토리 메서드, 프로퍼티 값…). 핵심은 XML·자바 설정·어노테이션 등 <b>출처가 달라도
 * 전부 BeanDefinition으로 정규화</b>된다는 점 — 그래서 한 컨테이너가 여러 설정 방식을 지원한다.
 */
public class BeanDefinition {

    private final Class<?> beanClass;
    private final String beanName;
    private final boolean primary;

    /** 클래스에 붙은 어노테이션에서 이름과 primary 여부를 유도한다. */
    public BeanDefinition(Class<?> beanClass) {
        this(beanClass,
                BeanNameGenerator.generate(requireBeanClass(beanClass)),
                beanClass.isAnnotationPresent(Primary.class));
    }

    public BeanDefinition(Class<?> beanClass, String beanName, boolean primary) {
        this.beanClass = requireBeanClass(beanClass);
        this.beanName = beanName;
        this.primary = primary;
    }

    private static Class<?> requireBeanClass(Class<?> beanClass) {
        if (beanClass == null) {
            throw new IllegalArgumentException("beanClass는 null일 수 없습니다.");
        }
        return beanClass;
    }

    public Class<?> getBeanClass() {
        return beanClass;
    }

    public String getBeanName() {
        return beanName;
    }

    /** 같은 타입 후보가 여럿일 때 기본으로 선택될 빈인가. */
    public boolean isPrimary() {
        return primary;
    }

    @Override
    public String toString() {
        return "BeanDefinition(" + beanName + " → " + beanClass.getName()
                + (primary ? ", primary" : "") + ")";
    }
}
