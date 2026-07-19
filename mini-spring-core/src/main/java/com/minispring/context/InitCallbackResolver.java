package com.minispring.context;

import com.minispring.annotation.PostConstruct;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 클래스에서 {@code @PostConstruct} 초기화 콜백을 찾는다.
 *
 * <p>생성자 "선택"을 {@link ConstructorResolver}로 떼어낸 것과 같은 이유로 분리했다 —
 * {@code BeanFactory}는 "언제 부를지"만 알고, "무엇을 부를지"는 여기가 안다.
 *
 * <h2>상속 처리</h2>
 * <b>부모의 콜백이 먼저</b> 실행된다. 부모가 준비되지 않은 상태에서 자식의 초기화가
 * 돌면 안 되기 때문이다 — 생성자 호출 순서와 같은 논리.
 * 자식이 같은 이름으로 오버라이드했다면 부모 쪽은 건너뛴다(두 번 부르지 않기 위해).
 */
class InitCallbackResolver {

    /**
     * @return 실행 순서대로 정렬된 콜백 목록 (부모 → 자식). 없으면 빈 목록
     * @throws BeanInitializationException 파라미터가 있거나, 한 클래스에 둘 이상일 때
     */
    List<Method> resolve(Class<?> beanClass) {
        List<Method> callbacks = new ArrayList<>();
        Set<String> overriddenNames = new LinkedHashSet<>();

        // 자식 → 부모 순으로 훑으며 모으고, 마지막에 뒤집어 부모가 먼저 오게 한다.
        for (Class<?> current = beanClass; current != null && current != Object.class;
             current = current.getSuperclass()) {

            Method found = findCallback(current);
            if (found == null) {
                continue;
            }
            // 자식이 같은 이름으로 이미 선언했다면 부모 것은 오버라이드된 것으로 본다.
            if (overriddenNames.add(found.getName())) {
                found.setAccessible(true);
                callbacks.add(found);
            }
        }

        java.util.Collections.reverse(callbacks);
        return callbacks;
    }

    private Method findCallback(Class<?> type) {
        // 선언 순서는 JVM이 보장하지 않으므로 이름으로 정렬해 예외 메시지를 안정화한다.
        List<Method> declared = new ArrayList<>(List.of(type.getDeclaredMethods()));
        declared.sort(Comparator.comparing(Method::getName));

        Method found = null;
        for (Method method : declared) {
            if (!method.isAnnotationPresent(PostConstruct.class)) {
                continue;
            }
            if (found != null) {
                throw new BeanInitializationException(type,
                        "@PostConstruct 메서드가 둘 이상입니다: "
                                + found.getName() + ", " + method.getName()
                                + " (초기화 순서를 정할 수 없으므로 하나만 남기세요)");
            }
            validate(type, method);
            found = method;
        }
        return found;
    }

    private void validate(Class<?> type, Method method) {
        if (method.getParameterCount() != 0) {
            // 콜백은 컨테이너가 부른다. 인자를 무엇으로 채울지 알 수 없다.
            throw new BeanInitializationException(type,
                    "@PostConstruct 메서드는 파라미터를 가질 수 없습니다: " + method.getName());
        }
        if (Modifier.isStatic(method.getModifiers())) {
            // static 메서드는 인스턴스 초기화라는 개념과 맞지 않는다.
            throw new BeanInitializationException(type,
                    "@PostConstruct 메서드는 static일 수 없습니다: " + method.getName());
        }
    }
}
