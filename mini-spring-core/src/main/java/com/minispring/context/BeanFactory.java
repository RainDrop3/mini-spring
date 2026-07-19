package com.minispring.context;

import com.minispring.scanner.ComponentScanner;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 가장 단순한 형태의 IoC 컨테이너.
 *
 * <h2>IoC(제어의 역전)</h2>
 * 지금까지 객체의 생성·연결은 개발자가 {@code new}로 직접 했다. 여기서는 그 제어권이
 * 컨테이너로 넘어간다. 사용하는 쪽은 "무엇이 필요한지"만 말하고({@link #getBean(Class)}),
 * "언제 어떻게 만들지"는 컨테이너가 정한다.
 *
 * <h2>초기화 전략</h2>
 * 생성자에서 스캔과 빈 생성을 모두 끝낸다(즉시 초기화). 설정 오류를 애플리케이션 기동 시점에
 * 바로 드러내기 위함 — 이 점에서 지연 초기화를 지원하는 실제 Spring의 BeanFactory보다
 * ApplicationContext 쪽에 가깝다.
 *
 * <h2>Phase 1의 범위</h2>
 * 기본 생성자만 지원하고 의존성 주입은 하지 않는다. Phase 2에서 {@link #createBean(Class)}
 * 한 곳만 "@Autowired 생성자 선택 + 의존성 재귀 해결"로 바꾸면 되도록 분리해 두었다.
 */
public class BeanFactory {

    private final SingletonRegistry registry = new SingletonRegistry();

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
        for (Class<?> componentClass : componentClasses) {
            registry.register(componentClass, createBean(componentClass));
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

        // 정확히 일치하는 빈이 있으면 그것을 우선한다.
        // (구현체 타입으로 조회했는데 하위 타입이 또 있어서 모호해지는 것을 막는다)
        if (registry.contains(requiredType)) {
            return requiredType.cast(registry.get(requiredType));
        }

        List<Class<?>> candidates = registry.findCandidates(requiredType);
        if (candidates.isEmpty()) {
            throw new NoSuchBeanException(requiredType);
        }
        if (candidates.size() > 1) {
            throw new NoUniqueBeanException(requiredType, candidates);
        }
        return requiredType.cast(registry.get(candidates.get(0)));
    }

    /** 등록된 빈 개수. */
    public int getBeanCount() {
        return registry.size();
    }

    /** 등록된 빈 전체(읽기 전용) — 학습·디버깅용으로 컨테이너 내부를 들여다보기 위한 창구. */
    public Map<Class<?>, Object> getBeans() {
        return registry.asMap();
    }

    /**
     * 빈 인스턴스를 만든다. Phase 2에서 확장될 유일한 지점.
     * <p>
     * 지금은 기본 생성자만 호출한다. {@code setAccessible(true)}를 주는 이유는
     * private 기본 생성자를 가진 클래스도 빈이 될 수 있어야 하기 때문 —
     * 컨테이너는 접근 제어를 넘어설 수 있다.
     */
    private Object createBean(Class<?> beanClass) {
        try {
            Constructor<?> constructor = beanClass.getDeclaredConstructor();
            constructor.setAccessible(true);
            return constructor.newInstance();
        } catch (NoSuchMethodException e) {
            throw new BeansException(
                    "기본 생성자가 없어 빈을 생성할 수 없습니다: " + beanClass.getName()
                            + " (Phase 1은 기본 생성자만 지원합니다)", e);
        } catch (InvocationTargetException e) {
            throw new BeansException(
                    "빈 생성자가 예외를 던졌습니다: " + beanClass.getName(), e.getCause());
        } catch (ReflectiveOperationException e) {
            throw new BeansException("빈을 생성할 수 없습니다: " + beanClass.getName(), e);
        }
    }
}
