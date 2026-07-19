package com.minispring.context;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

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

    /**
     * <b>지금 생성 중인</b> 빈들. 재귀 DFS의 현재 경로(스택)에 해당한다.
     * <p>
     * "이미 생성 완료"(위의 {@code singletons})와 "지금 생성 중"은 <b>다른 상태</b>다.
     * 이 둘을 구분하지 못하면 공유 의존성(A→C, B→C)을 순환으로 오탐한다.
     * 그래프 알고리즘의 검은색/회색 표시와 정확히 같은 구조.
     * <p>
     * {@link LinkedHashSet}인 이유: 순서가 유지되어야 예외 메시지에 순환 <b>경로</b>를 그릴 수 있다.
     */
    private final Set<Class<?>> inCreation = new LinkedHashSet<>();

    void register(Class<?> type, Object instance) {
        singletons.put(type, instance);
    }

    boolean contains(Class<?> type) {
        return singletons.containsKey(type);
    }

    Object get(Class<?> type) {
        return singletons.get(type);
    }

    boolean isInCreation(Class<?> type) {
        return inCreation.contains(type);
    }

    void markInCreation(Class<?> type) {
        inCreation.add(type);
    }

    /** 생성이 성공하든 실패하든 반드시 호출되어야 한다 (BeanFactory의 try-finally). */
    void clearInCreation(Class<?> type) {
        inCreation.remove(type);
    }

    /** 현재 생성 경로 스냅샷 — 순환 예외가 경로를 그릴 때 쓴다. */
    List<Class<?>> getCreationPath() {
        return List.copyOf(inCreation);
    }

    int size() {
        return singletons.size();
    }

    Map<Class<?>, Object> asMap() {
        return Collections.unmodifiableMap(singletons);
    }
}
