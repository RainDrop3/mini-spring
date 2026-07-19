package com.minispring.context;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 생성자 주입으로 순환 의존을 만났을 때.
 *
 * <p><b>생성자 주입은 순환을 원리적으로 풀 수 없다.</b> 생성자가 끝나야 객체가 존재하는데
 * A는 B의 완성을, B는 A의 완성을 기다린다 — 닭과 달걀이라 어떤 영리한 구현으로도 해결되지 않는다.
 * "안 만든 것"이 아니라 "못 만드는 것".
 *
 * <p>필드·setter 주입은 객체를 <b>먼저 만들고 나중에 채우므로</b> 미완성 객체의 참조를
 * 먼저 넘겨줄 수 있고, 그래서 Spring은 3단계 캐시({@code singletonObjects} /
 * {@code earlySingletonObjects} / {@code singletonFactories})로 순환을 푼다.
 * 즉 <b>주입 방식이 순환 가능 여부를 결정한다.</b> mini-spring은 생성자 주입만 지원하므로
 * 풀지 않고 알린다.
 *
 * <p>그리고 이것은 장점이다. 필드 주입은 순환을 조용히 삼켜 설계 문제를 감춘다.
 * 기동 시점에 터지는 편이 낫다 — Spring Boot 2.6부터 순환 의존이 기본 금지된 것도 같은 판단.
 */
public class CircularDependencyException extends BeansException {

    public CircularDependencyException(List<Class<?>> creationPath, Class<?> repeated) {
        super("순환 의존이 감지되었습니다: " + describeCycle(creationPath, repeated)
                + " — 생성자 주입은 순환을 해결할 수 없습니다."
                + " 두 빈이 사실 하나의 책임을 나눠 갖고 있지는 않은지 확인하세요.");
    }

    /**
     * 현재 생성 경로에서 순환 구간만 잘라 {@code A → B → C → A} 형태로 그린다.
     * <p>
     * 경로를 보여주려면 "생성 중" 추적이 <b>순서를 유지</b>해야 한다.
     * 순서 없는 Set이면 "순환이 있다"까지만 말할 수 있고 어디서 도는지는 못 알려준다.
     */
    private static String describeCycle(List<Class<?>> creationPath, Class<?> repeated) {
        List<Class<?>> cycle = new ArrayList<>(creationPath.subList(
                creationPath.indexOf(repeated), creationPath.size()));
        cycle.add(repeated);   // 시작점으로 되돌아오는 것을 눈에 보이게 한다

        return cycle.stream().map(Class::getSimpleName).collect(Collectors.joining(" → "));
    }
}
