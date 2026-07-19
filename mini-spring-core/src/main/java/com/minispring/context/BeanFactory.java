package com.minispring.context;

import com.minispring.annotation.AnnotationUtils;
import com.minispring.annotation.Qualifier;
import com.minispring.aop.ProxyFactory;
import com.minispring.scanner.ComponentScanner;

import java.lang.annotation.Annotation;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.util.Collections;
import java.util.LinkedHashMap;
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
    private final InitCallbackResolver initCallbackResolver = new InitCallbackResolver();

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
        BeanDefinition definition = resolveDefinition(requiredType, null);
        return requiredType.cast(checkAssignable(getOrCreate(definition), requiredType, definition));
    }

    /**
     * 이름과 타입으로 빈을 조회한다. 같은 타입의 구현체가 여럿일 때 하나를 지목하는 수단.
     *
     * @throws NoSuchBeanException 그 이름의 빈이 없거나 타입이 맞지 않을 때
     */
    public <T> T getBean(String name, Class<T> requiredType) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("조회할 빈 이름은 비어 있을 수 없습니다.");
        }
        if (requiredType == null) {
            throw new IllegalArgumentException("조회할 타입은 null일 수 없습니다.");
        }
        BeanDefinition definition = resolveDefinition(requiredType, name);
        return requiredType.cast(checkAssignable(getOrCreate(definition), requiredType, definition));
    }

    /**
     * 프록시로 감싸인 빈은 <b>구현 클래스 타입으로 조회할 수 없다</b>.
     * JDK 동적 프록시가 인터페이스만 구현하기 때문 — 그대로 두면 {@code ClassCastException}이
     * 나면서 원인을 알 수 없으므로, 무엇을 어떻게 고쳐야 하는지 알려준다.
     */
    private Object checkAssignable(Object instance, Class<?> requiredType,
                                   BeanDefinition definition) {
        if (requiredType.isInstance(instance)) {
            return instance;
        }
        throw new BeansException(definition.getBeanClass().getName()
                + " 빈은 부가기능(@LogExecutionTime) 때문에 프록시로 감싸여 있어"
                + " 구현 클래스 타입으로는 조회할 수 없습니다."
                + " 인터페이스 타입으로 조회하거나 주입받으세요."
                + " (요청한 타입: " + requiredType.getName()
                + ", 사용 가능: " + java.util.Arrays.toString(
                        definition.getBeanClass().getInterfaces()) + ")");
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
     * 지정한 어노테이션이 붙은 빈을 모두 찾는다. 메타 어노테이션을 통한 간접 부착도 인정한다.
     * <p>
     * "타입으로 하나 찾기"가 아니라 <b>"표시된 것 전부 모으기"</b>가 필요한 경우가 있다.
     * Phase 3의 웹 계층이 {@code @Controller} 빈을 전부 모아 요청 매핑 테이블을 만드는 것이 그렇다.
     * Spring의 {@code getBeansWithAnnotation}에 대응.
     *
     * @return 등록 순서를 유지한 읽기 전용 맵
     */
    public Map<Class<?>, Object> getBeansWithAnnotation(Class<? extends Annotation> annotationType) {
        if (annotationType == null) {
            throw new IllegalArgumentException("어노테이션 타입은 null일 수 없습니다.");
        }

        Map<Class<?>, Object> matched = new LinkedHashMap<>();
        for (Map.Entry<Class<?>, Object> entry : singletons.asMap().entrySet()) {
            if (AnnotationUtils.hasAnnotation(entry.getKey(), annotationType)) {
                matched.put(entry.getKey(), entry.getValue());
            }
        }
        return Collections.unmodifiableMap(matched);
    }

    /**
     * 요청 타입(과 선택적 이름)에 해당하는 정의를 하나로 특정한다.
     *
     * <h2>해소 순서</h2>
     * <ol>
     *   <li>이름(@Qualifier)이 주어졌으면 그것으로 필터 — <b>소비자의 명시적 지목이 가장 강하다</b></li>
     *   <li>후보가 하나면 확정</li>
     *   <li>정확히 일치하는 타입이 있으면 그것 (구조적 tie-break)</li>
     *   <li>{@code @Primary}가 정확히 하나면 그것</li>
     *   <li>그래도 남으면 {@link NoUniqueBeanException}</li>
     * </ol>
     *
     * <p>3번이 4번보다 앞인 것은 Phase 1에서 정한 규칙을 유지한 것이다 —
     * "그 타입을 콕 집어 요청했으면 그 타입을 준다". 실제 Spring은 자동 주입 후보를 고를 때
     * {@code @Primary}를 먼저 보므로 이 지점에서 미묘하게 다르다. 상속 관계인 빈이 둘 다
     * 등록되고 하위 타입에만 {@code @Primary}가 붙은, 드문 경우에만 차이가 난다.
     */
    private BeanDefinition resolveDefinition(Class<?> requiredType, String name) {
        List<BeanDefinition> candidates = definitions.findCandidates(requiredType);
        if (candidates.isEmpty()) {
            throw new NoSuchBeanException(requiredType);
        }

        if (name != null) {
            List<BeanDefinition> named = candidates.stream()
                    .filter(definition -> name.equals(definition.getBeanName()))
                    .toList();
            if (named.isEmpty()) {
                throw new NoSuchBeanException(requiredType, name);
            }
            if (named.size() > 1) {
                throw new NoUniqueBeanException(requiredType, beanClassesOf(named),
                        "'" + name + "' 이름을 가진 빈이 여럿입니다. 이름을 다르게 지으세요.");
            }
            return named.get(0);
        }

        if (candidates.size() == 1) {
            return candidates.get(0);
        }

        for (BeanDefinition candidate : candidates) {
            if (candidate.getBeanClass() == requiredType) {
                return candidate;
            }
        }

        List<BeanDefinition> primaries = candidates.stream()
                .filter(BeanDefinition::isPrimary)
                .toList();
        if (primaries.size() == 1) {
            return primaries.get(0);
        }
        if (primaries.size() > 1) {
            throw new NoUniqueBeanException(requiredType, beanClassesOf(primaries),
                    "@Primary가 여럿이라 기본값을 정할 수 없습니다. 하나만 남기세요.");
        }

        throw new NoUniqueBeanException(requiredType, beanClassesOf(candidates));
    }

    private static List<Class<?>> beanClassesOf(List<BeanDefinition> definitions) {
        return definitions.stream().map(BeanDefinition::getBeanClass).toList();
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
            // ① 인스턴스화 + 의존성 주입
            Object instance = createBean(definition);
            // ② 초기화 콜백 — 의존성이 모두 채워진 뒤에 실행되어야 한다
            initializeBean(instance, beanClass);
            // ③ 부가기능이 필요하면 프록시로 감싼다 (AOP)
            //    실제 Spring에서는 이 자리가 BeanPostProcessor의 후처리 단계다.
            //    단계를 쪼개두었기 때문에 여기에 끼워 넣을 수 있었다.
            Object exposed = ProxyFactory.wrapIfNeeded(instance, beanClass);
            // ④ 완성된 것만 캐시에 넣는다 (실제 Spring의 doCreateBean → addSingleton 순서와 같다)
            //    프록시가 만들어졌다면 캐시에 들어가는 것도 프록시다 —
            //    그래야 다른 빈에 주입될 때도 부가기능이 따라간다.
            singletons.register(beanClass, exposed);
            return exposed;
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

    /**
     * {@code @PostConstruct} 초기화 콜백을 실행한다.
     * <p>
     * <b>이 단계가 존재한다는 것 자체가 요점이다.</b> 생성자 호출 하나로 끝내면
     * "만들어졌고 의존성도 채워졌지만 아직 준비는 안 된" 시점이 없다.
     * 확장점은 단계를 쪼개야 생긴다 — 실제 Spring이 {@code doCreateBean}을
     * 인스턴스화·주입·초기화·후처리로 나눈 것과 같은 이유다.
     */
    private void initializeBean(Object instance, Class<?> beanClass) {
        for (Method callback : initCallbackResolver.resolve(beanClass)) {
            try {
                callback.invoke(instance);
            } catch (InvocationTargetException e) {
                throw new BeanInitializationException(beanClass, callback.getName(), e.getCause());
            } catch (ReflectiveOperationException e) {
                throw new BeanInitializationException(beanClass, callback.getName(), e);
            }
        }
    }

    /** 생성자 파라미터마다 의존 빈을 찾아 채운다. 여기서 재귀가 일어난다. */
    private Object[] resolveArguments(Class<?> beanClass, Constructor<?> constructor) {
        Parameter[] parameters = constructor.getParameters();
        Object[] arguments = new Object[parameters.length];

        for (int i = 0; i < parameters.length; i++) {
            Class<?> parameterType = parameters[i].getType();
            try {
                BeanDefinition dependency =
                        resolveDefinition(parameterType, qualifierOf(parameters[i]));
                arguments[i] = checkAssignable(getOrCreate(dependency), parameterType, dependency);
            } catch (NoSuchBeanException | NoUniqueBeanException e) {
                // 원인만 던지면 "무엇이 없는지"만 알 수 있다. "누가 그것을 필요로 했는지"를 붙인다.
                throw new UnsatisfiedDependencyException(beanClass, i, parameterType, e);
            }
        }
        return arguments;
    }

    /** 파라미터에 붙은 {@code @Qualifier}의 이름. 없으면 null. */
    private static String qualifierOf(Parameter parameter) {
        Qualifier qualifier = parameter.getAnnotation(Qualifier.class);
        return qualifier == null ? null : qualifier.value();
    }
}
