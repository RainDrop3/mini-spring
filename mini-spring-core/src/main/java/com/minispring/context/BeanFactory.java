package com.minispring.context;

import com.minispring.scanner.ComponentScanner;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * IoC 컨테이너 — 빈을 만들고, 의존성을 이어주고, 타입으로 조회하게 한다.
 *
 * <h2>IoC와 DI</h2>
 * Phase 1에서 객체 생성의 제어권이 컨테이너로 넘어갔다(IoC). Phase 2에서는 객체들 사이의
 * <b>연결</b>까지 컨테이너가 맡는다(DI). 빈은 자기가 무엇을 필요로 하는지 생성자로 선언만 하고,
 * 그것을 어디서 구해올지는 알지 못한다.
 *
 * <h2>2단계 초기화</h2>
 * <pre>
 * 1단계: 스캔 결과를 BeanDefinition으로 전부 등록  ← "누가 존재할 예정인가"
 * 2단계: 각 정의를 인스턴스로 생성 (의존성은 재귀 해결)
 * </pre>
 * 나누지 않으면 순서 의존성이 생긴다. A를 만들 차례에 B가 아직 등록조차 되지 않았다면
 * 주입할 수 없기 때문이다. <b>선언은 순서와 무관하게, 생성은 필요한 순서대로.</b>
 *
 * <h2>의존성 해결은 그래프 순회다</h2>
 * 빈들은 의존 관계로 방향 그래프를 이룬다. {@link #getOrCreate}의 재귀는 곧 DFS이고,
 * {@link SingletonRegistry}는 방문 표시(memoization)다.
 *
 * <h2>Phase 2의 범위</h2>
 * 생성자 주입만 지원한다(필드·setter 주입 없음). 후보가 여럿일 때의 해소는 Day 8.
 */
public class BeanFactory {

    private final BeanDefinitionRegistry definitions = new BeanDefinitionRegistry();
    private final SingletonRegistry singletons = new SingletonRegistry();
    private final ConstructorResolver constructorResolver = new ConstructorResolver();

    /**
     * 지정한 패키지 이하의 {@code @Component} 클래스를 모두 찾아 싱글톤으로 등록한다.
     *
     * @param basePackage 스캔 시작 패키지
     */
    public BeanFactory(String basePackage) {
        this(new ComponentScanner().scan(basePackage));
    }

    /** 스캔 결과를 직접 넘기는 생성자 — 테스트에서 빈 구성을 명시적으로 통제할 때 쓴다. */
    public BeanFactory(Set<Class<?>> componentClasses) {
        // 1단계 — 정의 등록. 아직 아무것도 만들지 않는다.
        for (Class<?> componentClass : componentClasses) {
            definitions.register(new BeanDefinition(componentClass));
        }

        // 2단계 — 전부 생성(즉시 초기화). 의존성이 있으면 그쪽이 먼저 만들어진다.
        // 설정 오류를 애플리케이션 기동 시점에 바로 드러내기 위함.
        for (BeanDefinition definition : definitions.getAll()) {
            getOrCreate(definition);
        }
    }

    /**
     * 타입으로 빈을 조회한다. 인터페이스·상위 타입으로 조회하면 대입 가능한 구현체를 돌려준다.
     *
     * @throws NoSuchBeanException   해당 타입의 빈이 없을 때
     * @throws NoUniqueBeanException 해당 타입의 빈이 둘 이상이라 특정할 수 없을 때
     */
    public <T> T getBean(Class<T> requiredType) {
        if (requiredType == null) {
            throw new IllegalArgumentException("조회할 타입은 null일 수 없습니다.");
        }
        return requiredType.cast(getOrCreate(resolveDefinition(requiredType)));
    }

    /** 등록된 빈 개수. */
    public int getBeanCount() {
        return singletons.size();
    }

    /** 등록된 빈 전체(읽기 전용) — 학습·디버깅용으로 컨테이너 내부를 들여다보기 위한 창구. */
    public Map<Class<?>, Object> getBeans() {
        return singletons.asMap();
    }

    /**
     * 요청 타입에 해당하는 정의를 하나로 특정한다.
     * <p>
     * <b>정확히 일치하는 타입이 있으면 그것을 우선</b>한다. 구현체 타입으로 조회했는데
     * 그 하위 타입 빈이 또 있어서 모호해지는 것을 막기 위한 tie-break 규칙 —
     * 실제 Spring도 같은 판단을 한다. (Day 8에서 @Primary/@Qualifier가 이 뒤에 붙는다)
     */
    private BeanDefinition resolveDefinition(Class<?> requiredType) {
        if (definitions.contains(requiredType)) {
            return definitions.get(requiredType);
        }

        List<BeanDefinition> candidates = definitions.findCandidates(requiredType);
        if (candidates.isEmpty()) {
            throw new NoSuchBeanException(requiredType);
        }
        if (candidates.size() > 1) {
            throw new NoUniqueBeanException(requiredType,
                    candidates.stream().map(BeanDefinition::getBeanClass).toList());
        }
        return candidates.get(0);
    }

    /**
     * 이미 만들어졌으면 캐시에서, 아니면 지금 만든다.
     * <p>
     * 앞의 캐시 조회가 <b>재귀의 종료 조건</b>이자 싱글톤 보장이다. 이것이 없으면
     * 공유 의존성(A→C, B→C)의 C가 두 번 생성되어 싱글톤이 조용히 깨진다.
     */
    private Object getOrCreate(BeanDefinition definition) {
        Class<?> beanClass = definition.getBeanClass();
        if (singletons.contains(beanClass)) {
            return singletons.get(beanClass);
        }

        // 캐시에 없는데 이미 생성 중이라면, 자기 자신을 만드는 도중에 자기 자신이 다시 필요해진 것.
        // 위의 캐시 조회가 먼저이기 때문에 공유 의존성(A→C, B→C)은 여기까지 오지 않는다.
        if (singletons.isInCreation(beanClass)) {
            throw new CircularDependencyException(singletons.getCreationPath(), beanClass);
        }

        singletons.markInCreation(beanClass);
        try {
            Object instance = createBean(definition);
            singletons.register(beanClass, instance);
            return instance;
        } finally {
            // 실패해도 반드시 지운다. 남겨두면 이후의 정상적인 생성 시도가 순환으로 오탐된다.
            singletons.clearInCreation(beanClass);
        }
    }

    /**
     * 생성자를 고르고, 파라미터를 재귀적으로 채워 인스턴스를 만든다.
     * <p>
     * Phase 1에서 "기본 생성자 호출" 한 줄이던 곳. 확장 지점을 이 메서드로 고립시켜 둔 덕에
     * 주입 로직 추가가 여기서 끝났다.
     */
    private Object createBean(BeanDefinition definition) {
        Class<?> beanClass = definition.getBeanClass();
        Constructor<?> constructor = constructorResolver.resolve(beanClass);
        Object[] arguments = resolveArguments(beanClass, constructor);

        try {
            return constructor.newInstance(arguments);
        } catch (InvocationTargetException e) {
            throw new BeansException(
                    "빈 생성자가 예외를 던졌습니다: " + beanClass.getName(), e.getCause());
        } catch (ReflectiveOperationException e) {
            throw new BeansException("빈을 생성할 수 없습니다: " + beanClass.getName(), e);
        }
    }

    /** 생성자 파라미터마다 의존 빈을 찾아 채운다. 여기서 재귀가 일어난다. */
    private Object[] resolveArguments(Class<?> beanClass, Constructor<?> constructor) {
        Class<?>[] parameterTypes = constructor.getParameterTypes();
        Object[] arguments = new Object[parameterTypes.length];

        for (int i = 0; i < parameterTypes.length; i++) {
            try {
                arguments[i] = getOrCreate(resolveDefinition(parameterTypes[i]));
            } catch (NoSuchBeanException | NoUniqueBeanException e) {
                // 원인만 던지면 "무엇이 없는지"만 알 수 있다. "누가 그것을 필요로 했는지"를 붙인다.
                throw new UnsatisfiedDependencyException(beanClass, i, parameterTypes[i], e);
            }
        }
        return arguments;
    }
}
