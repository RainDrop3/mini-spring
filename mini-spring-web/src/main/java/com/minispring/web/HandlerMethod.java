package com.minispring.web;

import java.lang.reflect.Method;

/**
 * 요청을 처리할 <b>빈 인스턴스와 메서드의 쌍</b>.
 *
 * <p>둘 다 있어야 호출할 수 있다는 게 전부다. {@code Method}만으로는 "누구의" 메서드인지
 * 알 수 없고, 빈만으로는 "어느" 메서드인지 알 수 없다.
 * 리플렉션의 {@code method.invoke(bean, args)} 시그니처가 이 쌍을 요구한다.
 *
 * <p>Spring에도 같은 이름의 클래스가 있다.
 */
public final class HandlerMethod {

    private final Object bean;
    private final Method method;

    public HandlerMethod(Object bean, Method method) {
        if (bean == null || method == null) {
            throw new IllegalArgumentException("bean과 method는 null일 수 없습니다.");
        }
        this.bean = bean;
        this.method = method;
        // private 핸들러 메서드도 호출할 수 있게 한다 (Phase 1에서 배운 접근 제어 우회).
        this.method.setAccessible(true);
    }

    public Object getBean() {
        return bean;
    }

    public Method getMethod() {
        return method;
    }

    @Override
    public String toString() {
        return bean.getClass().getSimpleName() + "#" + method.getName();
    }
}
