package com.minispring.context;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * <b>완성된</b> 싱글톤 빈의 캐시.
 *
 * <p><b>싱글톤 레지스트리 패턴</b>: GoF 싱글톤(private 생성자 + static getInstance)과 달리
 * 클래스 코드에 아무 흔적도 남기지 않는다. 평범한 클래스를 컨테이너가 딱 하나만 만들어
 * 이 Map에 담아둘 뿐이다. 그래서 빈 클래스는 테스트에서 그냥 {@code new} 할 수도 있다.
 *
 * <p>Day 6에서 타입 후보 탐색 책임을 {@link BeanDefinitionRegistry}로 넘기고,
 * 이 클래스는 "이미 만들어진 것을 돌려주는" 캐시 역할만 남겼다.
 * 의존성 그래프를 재귀 순회(DFS)할 때 <b>이 캐시가 곧 방문 표시(memoization)</b>이며,
 * 동시에 싱글톤 보장 그 자체다 — 캐시 조회를 빠뜨리는 순간 공유 의존성이 두 번 생성된다.
 */
class SingletonRegistry {

    /** 생성 순서를 유지해 디버깅 결과가 실행마다 흔들리지 않게 한다. */
    private final Map<Class<?>, Object> singletons = new LinkedHashMap<>();

    void register(Class<?> type, Object instance) {
        singletons.put(type, instance);
    }

    boolean contains(Class<?> type) {
        return singletons.containsKey(type);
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
