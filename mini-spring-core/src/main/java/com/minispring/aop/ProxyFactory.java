package com.minispring.aop;

import com.minispring.annotation.LogExecutionTime;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

/**
 * 부가기능이 필요한 빈을 <b>동적 프록시</b>로 감싼다. 스프린트 계획서 2장 "(선택) AOP".
 *
 * <h2>동적 프록시의 원리</h2>
 * {@link Proxy#newProxyInstance}는 지정한 인터페이스들을 구현하는 클래스를
 * <b>런타임에 만들어낸다</b>. 그 클래스의 모든 메서드 호출은 {@link InvocationHandler}
 * 하나로 모이고, 거기서 원본 호출 앞뒤에 무엇이든 끼워 넣을 수 있다.
 *
 * <pre>
 * 호출자 → [프록시] → InvocationHandler(측정 시작 → 원본 호출 → 측정 종료) → 원본 빈
 * </pre>
 *
 * <p>원본 클래스는 자기가 감싸였다는 사실을 모른다. <b>이것이 AOP가 "원본을 건드리지 않는다"는
 * 말의 실체</b>다 — 마법이 아니라 런타임에 만들어진 대리 객체다.
 *
 * <h2>인터페이스가 있어야만 동작한다</h2>
 * JDK 동적 프록시는 <b>인터페이스 기반</b>이다. 인터페이스가 없는 클래스는 감쌀 수 없다.
 * 실제 Spring이 CGLIB(현재는 ByteBuddy)로 클래스 프록시까지 지원하는 이유가 정확히 이 제약이고,
 * 그래서 Spring에서도 "인터페이스로 주입받으라"는 조언이 오래 통용됐다.
 *
 * <p>mini-spring은 여기서 멈춘다 — 바이트코드 생성 라이브러리를 쓰면 "순수 JDK만"이라는
 * 제약이 깨지기 때문이다. 대신 <b>감쌀 수 없는 경우를 조용히 넘기지 않고 알린다.</b>
 */
public final class ProxyFactory {

    private ProxyFactory() {
    }

    /**
     * 부가기능이 필요하면 프록시로 감싸고, 아니면 원본을 그대로 돌려준다.
     *
     * @throws ProxyCreationException {@code @LogExecutionTime}이 붙었는데 인터페이스가 없어
     *                                감쌀 수 없을 때
     */
    public static Object wrapIfNeeded(Object bean, Class<?> beanClass) {
        if (!needsProxy(beanClass)) {
            return bean;
        }

        Class<?>[] interfaces = beanClass.getInterfaces();
        if (interfaces.length == 0) {
            throw new ProxyCreationException(beanClass);
        }

        return Proxy.newProxyInstance(
                beanClass.getClassLoader(),
                interfaces,
                new ExecutionTimeInvocationHandler(bean, beanClass));
    }

    /** 클래스에 붙었거나, 메서드 중 하나에라도 붙어 있으면 프록시 대상. */
    private static boolean needsProxy(Class<?> beanClass) {
        if (beanClass.isAnnotationPresent(LogExecutionTime.class)) {
            return true;
        }
        for (Method method : beanClass.getDeclaredMethods()) {
            if (method.isAnnotationPresent(LogExecutionTime.class)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 프록시의 모든 호출이 지나는 한 지점.
     * <p>
     * Phase 3의 {@code DispatcherServlet}이 모든 요청의 단일 진입점이었던 것과 같은 구조 —
     * <b>한 곳으로 모아야 공통 처리를 넣을 수 있다.</b>
     */
    private record ExecutionTimeInvocationHandler(Object target, Class<?> targetClass)
            implements InvocationHandler {

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
            if (!shouldMeasure(method)) {
                return invokeTarget(method, args);
            }

            long start = System.nanoTime();
            try {
                return invokeTarget(method, args);
            } finally {
                // 예외가 나도 측정은 남긴다. 느린 실패도 알아야 할 정보다.
                ExecutionTimeLog.record(
                        targetClass.getSimpleName() + "#" + method.getName(),
                        System.nanoTime() - start);
            }
        }

        private Object invokeTarget(Method method, Object[] args) throws Throwable {
            try {
                // 인터페이스의 Method로는 구현체의 어노테이션을 볼 수 없으므로
                // 대상 클래스에서 같은 시그니처의 메서드를 찾아 호출한다.
                return resolveTargetMethod(method).invoke(target, args);
            } catch (InvocationTargetException e) {
                // 리플렉션 래핑을 벗겨 원본 예외를 그대로 던진다.
                // 벗기지 않으면 호출자의 catch 절이 매칭되지 않는다 — Phase 3에서 배운 것.
                throw e.getCause();
            }
        }

        private Method resolveTargetMethod(Method interfaceMethod) throws NoSuchMethodException {
            Method targetMethod = targetClass.getDeclaredMethod(
                    interfaceMethod.getName(), interfaceMethod.getParameterTypes());
            targetMethod.setAccessible(true);
            return targetMethod;
        }

        /** 클래스 단위로 붙었으면 전부, 아니면 어노테이션이 붙은 메서드만. */
        private boolean shouldMeasure(Method interfaceMethod) {
            if (targetClass.isAnnotationPresent(LogExecutionTime.class)) {
                return true;
            }
            try {
                return resolveTargetMethod(interfaceMethod)
                        .isAnnotationPresent(LogExecutionTime.class);
            } catch (NoSuchMethodException e) {
                return false;
            }
        }
    }
}
