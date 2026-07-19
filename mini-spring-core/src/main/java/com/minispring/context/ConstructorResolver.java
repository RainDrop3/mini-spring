package com.minispring.context;

import com.minispring.annotation.Autowired;

import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * 빈을 만들 때 <b>어느 생성자를 쓸지</b>만 결정한다.
 *
 * <h2>선택 규칙 (실제 Spring과 동일)</h2>
 * <ol>
 *   <li>{@code @Autowired}가 붙은 생성자가 있으면 그것 — <b>2개 이상이면 예외</b></li>
 *   <li>없고 생성자가 정확히 1개면 그것 (Spring 4.3+ 단일 생성자 암묵 주입)</li>
 *   <li>없고 여러 개면 기본 생성자, 그마저 없으면 예외</li>
 * </ol>
 *
 * <p>2번이 "생성자가 하나면 {@code @Autowired}를 생략해도 된다"의 정체다.
 * 문법적 특례가 아니라 <b>고를 것이 하나뿐이라 모호하지 않다</b>는 논리적 귀결일 뿐이다.
 *
 * <p>생성자 "선택"과 의존성 "해결"은 다른 관심사라서 클래스를 나눠 둔다.
 * Day 8에서 해소 규칙(@Primary/@Qualifier)이 복잡해져도 이 클래스는 바뀌지 않는다.
 */
public class ConstructorResolver {

    /**
     * @return 빈 생성에 사용할 생성자 (호출 가능하도록 {@code setAccessible} 처리됨)
     * @throws NoSuitableConstructorException 생성자를 하나로 특정할 수 없을 때
     */
    public Constructor<?> resolve(Class<?> beanClass) {
        Constructor<?>[] declared = beanClass.getDeclaredConstructors();

        List<Constructor<?>> annotated = new ArrayList<>();
        for (Constructor<?> constructor : declared) {
            if (constructor.isAnnotationPresent(Autowired.class)) {
                annotated.add(constructor);
            }
        }

        Constructor<?> chosen;
        if (annotated.size() > 1) {
            // 컨테이너가 임의로 고르면 어느 쪽이 쓰였는지 코드만 봐서는 알 수 없게 된다.
            throw new NoSuitableConstructorException(beanClass,
                    "@Autowired가 붙은 생성자가 " + annotated.size() + "개입니다. 하나만 남기세요.");
        } else if (annotated.size() == 1) {
            chosen = annotated.get(0);
        } else if (declared.length == 1) {
            // 규칙 2 — 선택의 여지가 없으므로 @Autowired 없이도 주입 대상이 된다.
            chosen = declared[0];
        } else {
            // 규칙 3 — 여럿 중 무엇을 쓸지 알 수 없으니, 의존성이 없는 기본 생성자로 물러선다.
            chosen = findDefaultConstructor(declared)
                    .orElseThrow(() -> new NoSuitableConstructorException(beanClass,
                            "생성자가 " + declared.length + "개인데 @Autowired 표시도, "
                                    + "기본 생성자도 없습니다."));
        }

        // private 생성자를 가진 클래스도 빈이 될 수 있어야 한다 (Phase 1에서 확인한 규칙).
        chosen.setAccessible(true);
        return chosen;
    }

    private Optional<Constructor<?>> findDefaultConstructor(Constructor<?>[] declared) {
        for (Constructor<?> constructor : declared) {
            if (constructor.getParameterCount() == 0) {
                return Optional.of(constructor);
            }
        }
        return Optional.empty();
    }
}
