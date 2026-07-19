package com.minispring.context;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 빈 정의를 보관하고 타입으로 후보를 찾아준다.
 *
 * <p>Phase 1에서는 이 탐색을 {@code SingletonRegistry}가 <b>인스턴스</b> 기준으로 했다.
 * 의존성 주입이 들어오면서 <b>정의</b> 기준으로 바뀌어야 했다 — 아직 생성되지 않은 빈도
 * 후보가 될 수 있어야 하기 때문이다. 인스턴스만 보면 "생성 순서에 따라 주입이 성공하기도
 * 실패하기도 하는" 컨테이너가 된다.
 */
class BeanDefinitionRegistry {

    /** 등록 순서를 유지해 예외 메시지와 생성 순서가 실행마다 흔들리지 않게 한다. */
    private final Map<Class<?>, BeanDefinition> definitions = new LinkedHashMap<>();

    void register(BeanDefinition definition) {
        definitions.put(definition.getBeanClass(), definition);
    }

    boolean contains(Class<?> beanClass) {
        return definitions.containsKey(beanClass);
    }

    BeanDefinition get(Class<?> beanClass) {
        return definitions.get(beanClass);
    }

    /**
     * 요청 타입에 <b>대입 가능한</b> 정의를 모두 찾는다.
     * {@code type.isAssignableFrom(beanClass)} 한 줄이 다형 조회의 전부라는 점은
     * Phase 1과 같다. 달라진 것은 대상이 인스턴스가 아니라 정의라는 것뿐.
     */
    List<BeanDefinition> findCandidates(Class<?> requiredType) {
        List<BeanDefinition> candidates = new ArrayList<>();
        for (BeanDefinition definition : definitions.values()) {
            if (requiredType.isAssignableFrom(definition.getBeanClass())) {
                candidates.add(definition);
            }
        }
        return candidates;
    }

    Collection<BeanDefinition> getAll() {
        return Collections.unmodifiableCollection(definitions.values());
    }

    int size() {
        return definitions.size();
    }
}
