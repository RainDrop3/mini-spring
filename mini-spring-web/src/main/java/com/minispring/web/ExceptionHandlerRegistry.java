package com.minispring.web;

import com.minispring.context.BeanFactory;
import com.minispring.web.annotation.Controller;
import com.minispring.web.annotation.ExceptionHandler;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 예외 타입 → 처리 메서드 매핑.
 *
 * <h2>가장 가까운 상위 타입이 이긴다</h2>
 * {@code IllegalArgumentException}이 던져졌을 때 {@code @ExceptionHandler(RuntimeException.class)}와
 * {@code @ExceptionHandler(Exception.class)}가 둘 다 있으면 <b>더 구체적인</b> 전자가 이긴다.
 * 상속 거리를 세어 가장 가까운 것을 고른다.
 *
 * <p>"더 구체적인 것이 이긴다"는 규칙이 이 프로젝트에서 세 번째로 나온다 —
 * Phase 2의 {@code @Qualifier} &gt; {@code @Primary}, Day 9의 정적 경로 &gt; 경로 변수 패턴,
 * 그리고 여기. 프레임워크 설계에 반복되는 원리다.
 *
 * <h2>적용 범위는 컨트롤러 단위</h2>
 * 예외가 난 컨트롤러 안의 핸들러만 후보다. 실제 Spring과 같은 규칙이고,
 * 그래서 전역 처리를 하려면 {@code @ControllerAdvice}가 따로 필요하다.
 */
public class ExceptionHandlerRegistry {

    private final Map<Class<?>, List<Registration>> byController = new LinkedHashMap<>();

    /** 컨테이너의 {@code @Controller} 빈에서 예외 핸들러를 모은다. */
    public ExceptionHandlerRegistry(BeanFactory beanFactory) {
        for (Object controller : beanFactory.getBeansWithAnnotation(Controller.class).values()) {
            registerController(controller);
        }
    }

    /** 예외 핸들러가 없는 컨테이너용. */
    public ExceptionHandlerRegistry() {
    }

    private void registerController(Object controller) {
        List<Method> methods = new ArrayList<>(List.of(controller.getClass().getDeclaredMethods()));
        methods.sort(Comparator.comparing(Method::getName));

        for (Method method : methods) {
            ExceptionHandler annotation = method.getAnnotation(ExceptionHandler.class);
            if (annotation == null) {
                continue;
            }
            for (Class<? extends Throwable> exceptionType : annotation.value()) {
                register(controller, exceptionType, new HandlerMethod(controller, method));
            }
        }
    }

    private void register(Object controller, Class<? extends Throwable> exceptionType,
                          HandlerMethod handlerMethod) {
        List<Registration> registrations =
                byController.computeIfAbsent(controller.getClass(), key -> new ArrayList<>());

        for (Registration existing : registrations) {
            if (existing.exceptionType == exceptionType) {
                throw new AmbiguousExceptionHandlerException(
                        exceptionType, existing.handlerMethod, handlerMethod);
            }
        }
        registrations.add(new Registration(exceptionType, handlerMethod));
    }

    /**
     * 이 컨트롤러에서 난 예외를 처리할 핸들러를 찾는다.
     *
     * @return 가장 구체적인 핸들러. 없으면 비어 있는 값
     */
    public Optional<HandlerMethod> find(Object controller, Throwable exception) {
        List<Registration> registrations = byController.get(controller.getClass());
        if (registrations == null) {
            return Optional.empty();
        }

        Registration best = null;
        int bestDistance = Integer.MAX_VALUE;
        for (Registration registration : registrations) {
            int distance = inheritanceDistance(exception.getClass(), registration.exceptionType);
            if (distance >= 0 && distance < bestDistance) {
                best = registration;
                bestDistance = distance;
            }
        }
        return Optional.ofNullable(best).map(registration -> registration.handlerMethod);
    }

    /**
     * {@code thrown}에서 {@code declared}까지 상속 계단을 몇 칸 올라가야 하는가.
     * 같은 타입이면 0, 부모면 1… 관계가 없으면 -1.
     * <p>
     * 예외는 클래스이므로 superclass 사슬만 따라가면 충분하다(인터페이스는 고려하지 않는다).
     */
    private static int inheritanceDistance(Class<?> thrown, Class<?> declared) {
        int distance = 0;
        for (Class<?> current = thrown; current != null; current = current.getSuperclass()) {
            if (current == declared) {
                return distance;
            }
            distance++;
        }
        return -1;
    }

    private record Registration(Class<? extends Throwable> exceptionType,
                                HandlerMethod handlerMethod) {
    }
}
