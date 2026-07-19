package com.minispring.context;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 생성된 싱글톤 빈을 보관하는 저장소.
 * <p>
 * <b>싱글톤 레지스트리 패턴</b>: GoF 싱글톤(private 생성자 + static getInstance)과 달리
 * 클래스 코드에 아무 흔적도 남기지 않는다. 평범한 클래스를 컨테이너가 딱 하나만 만들어
 * 이 Map에 담아둘 뿐이다. 그래서 빈 클래스는 테스트에서 그냥 {@code new} 할 수도 있다.
 *
 * <p>저장 구조를 BeanFactory에서 분리해 둔 이유: Phase 2에서 순환 의존 탐지를 위해
 * "생성 중인 빈" 추적이 추가되면 변경이 이 클래스 안에서 끝나게 하기 위함.
 */
class SingletonRegistry {

    /** 등록 순서를 유지해 예외 메시지·디버깅 결과가 실행마다 흔들리지 않게 한다. */
    private final Map<Class<?>, Object> singletons = new LinkedHashMap<>();

    void register(Class<?> type, Object instance) {
        singletons.put(type, instance);
    }

    boolean contains(Class<?> type) {
        return singletons.containsKey(type);
    }

    /**
     * 요청 타입에 <b>대입 가능한</b> 빈을 모두 찾는다.
     * <p>
     * {@code type.isAssignableFrom(beanType)}이 다형 조회의 전부다.
     * 이것이 있어야 인터페이스 타입으로 구현체를 받을 수 있고,
     * Phase 2의 byType 의존성 주입도 같은 규칙 위에서 동작한다.
     */
    List<Class<?>> findCandidates(Class<?> type) {
        List<Class<?>> candidates = new ArrayList<>();
        for (Class<?> beanType : singletons.keySet()) {
            if (type.isAssignableFrom(beanType)) {
                candidates.add(beanType);
            }
        }
        return candidates;
    }

    Object get(Class<?> type) {
        return singletons.get(type);
    }

    int size() {
        return singletons.size();
    }

    Map<Class<?>, Object> asMap() {
        return Collections.unmodifiableMap(singletons);
    }
}
