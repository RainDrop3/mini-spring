package com.minispring.web;

import com.minispring.context.BeanFactory;
import com.minispring.web.annotation.Controller;
import com.minispring.web.annotation.RequestMapping;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * "{@code GET /hello} → 어떤 메서드"를 정하는 매핑 테이블.
 *
 * <p>웹 프레임워크의 심장처럼 보이지만, 실체는 <b>등록된 조건들을 훑어 첫 매칭을 찾는 리스트</b>다.
 * 마법처럼 보이던 것이 자료구조 하나로 환원되는 지점.
 *
 * <h2>만들어지는 과정</h2>
 * <pre>
 * BeanFactory
 *   → getBeansWithAnnotation(Controller.class)   ← @Controller 빈만 추린다
 *   → 각 빈의 선언된 메서드 중 @RequestMapping이 붙은 것
 *   → (RequestMappingInfo, HandlerMethod) 쌍으로 등록
 * </pre>
 *
 * <h2>우선순위</h2>
 * 정적 경로가 경로 변수 패턴을 이긴다. {@code /users/me}와 {@code /users/{id}}가 둘 다
 * 등록되어 있으면 {@code /users/me} 요청은 전자로 간다 — <b>더 구체적인 것이 이긴다</b>는
 * 규칙은 Phase 2의 {@code @Qualifier} &gt; {@code @Primary}와 같은 원리다.
 */
public class HandlerMapping {

    private final List<Registration> registrations = new ArrayList<>();

    /** 컨테이너에서 {@code @Controller} 빈을 모아 매핑 테이블을 만든다. */
    public HandlerMapping(BeanFactory beanFactory) {
        for (Object controller : beanFactory.getBeansWithAnnotation(Controller.class).values()) {
            registerController(controller);
        }
        sortByPriority();
    }

    private void registerController(Object controller) {
        // getDeclaredMethods()의 순서는 JVM이 보장하지 않으므로 이름으로 정렬해
        // 중복 매핑 예외 메시지가 실행마다 흔들리지 않게 한다.
        List<Method> methods = new ArrayList<>(List.of(controller.getClass().getDeclaredMethods()));
        methods.sort(Comparator.comparing(Method::getName));

        for (Method method : methods) {
            RequestMapping mapping = method.getAnnotation(RequestMapping.class);
            if (mapping != null) {
                register(RequestMappingInfo.of(mapping.value(), mapping.method()),
                        new HandlerMethod(controller, method));
            }
        }
    }

    private void register(RequestMappingInfo info, HandlerMethod handlerMethod) {
        for (Registration existing : registrations) {
            if (existing.info.overlaps(info)) {
                throw new AmbiguousMappingException(info, existing.handlerMethod, handlerMethod);
            }
        }
        registrations.add(new Registration(info, handlerMethod));
    }

    /** 정적 경로를 앞으로 — 조회는 첫 매칭을 쓰므로 순서가 곧 우선순위다. */
    private void sortByPriority() {
        registrations.sort(Comparator.comparing(
                registration -> registration.info.getPattern().isStatic() ? 0 : 1));
    }

    /**
     * 요청을 처리할 핸들러를 찾는다.
     *
     * @return 경로와 메서드가 모두 맞는 핸들러. 없으면 비어 있는 값
     */
    public Optional<HandlerMatch> find(HttpMethod method, String path) {
        for (Registration registration : registrations) {
            if (!registration.info.allows(method)) {
                continue;
            }
            Optional<Map<String, String>> variables = registration.info.getPattern().match(path);
            if (variables.isPresent()) {
                return Optional.of(new HandlerMatch(registration.handlerMethod, variables.get()));
            }
        }
        return Optional.empty();
    }

    /**
     * 이 경로가 허용하는 HTTP 메서드 전체.
     * <p>
     * <b>404와 405를 구분하기 위해</b> 필요하다. 결과가 비어 있으면 경로 자체가 없는 것(404),
     * 비어 있지 않은데 {@link #find}가 실패했다면 메서드가 맞지 않는 것(405).
     * 매핑 조회를 두 단계로 나누지 않으면 모든 실패가 404가 되어버린다 —
     * 에러 응답의 정확도도 프레임워크의 품질이다.
     */
    public Set<HttpMethod> findAllowedMethods(String path) {
        Set<HttpMethod> allowed = EnumSet.noneOf(HttpMethod.class);
        for (Registration registration : registrations) {
            if (registration.info.getPattern().match(path).isPresent()) {
                allowed.addAll(registration.info.getMethods());
            }
        }
        return allowed;
    }

    /** 등록된 매핑 개수 — 테스트·디버깅용. */
    public int size() {
        return registrations.size();
    }

    private record Registration(RequestMappingInfo info, HandlerMethod handlerMethod) {
    }
}
