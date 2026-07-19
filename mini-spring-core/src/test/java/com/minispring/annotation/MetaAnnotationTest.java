package com.minispring.annotation;

import com.minispring.context.BeanFactory;
import com.minispring.sample.MemoryMemberRepository;
import com.minispring.sample.PlainClass;
import com.minispring.sample.edge.ComponentAnnotation;
import com.minispring.scanner.ComponentScanner;
import com.minispring.stereotype.CustomStereotype;
import com.minispring.stereotype.DeeplyMarked;
import com.minispring.stereotype.OrderRepository;
import com.minispring.stereotype.OrderService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.annotation.Documented;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Day 8 — 메타 어노테이션 재귀 해석 검증.
 */
class MetaAnnotationTest {

    private static final String STEREOTYPE_PACKAGE = "com.minispring.stereotype";

    @Test
    @DisplayName("@Service / @Repository가 붙은 클래스도 빈으로 스캔된다")
    void 스테레오타입_어노테이션도_스캔된다() {
        Set<Class<?>> found = new ComponentScanner().scan(STEREOTYPE_PACKAGE);

        assertTrue(found.contains(OrderService.class));
        assertTrue(found.contains(OrderRepository.class));
    }

    @Test
    @DisplayName("메타 어노테이션이 두 단계 떨어져 있어도 찾아낸다 (@CustomStereotype → @Service → @Component)")
    void 재귀는_한_단계에서_멈추지_않는다() {
        assertTrue(AnnotationUtils.isComponent(DeeplyMarked.class));
        assertTrue(new ComponentScanner().scan(STEREOTYPE_PACKAGE).contains(DeeplyMarked.class));
    }

    @Test
    @DisplayName("스테레오타입으로 표시된 빈도 주입을 받는다")
    void 스테레오타입_빈도_주입된다() {
        BeanFactory factory = new BeanFactory(STEREOTYPE_PACKAGE);

        assertSame(factory.getBean(OrderRepository.class),
                factory.getBean(OrderService.class).getRepository());
    }

    @Test
    @DisplayName("메타 어노테이션의 value()가 빈 이름이 된다 (@AliasFor 없는 단순화 버전)")
    void 메타_어노테이션의_value가_이름이_된다() {
        BeanFactory factory = new BeanFactory(STEREOTYPE_PACKAGE);

        // @Service("주문서비스") — @Component가 아니라 @Service에 붙은 값이다.
        assertSame(factory.getBean(OrderService.class),
                factory.getBean("주문서비스", OrderService.class));
    }

    @Test
    @DisplayName("@Component 없는 클래스는 여전히 제외된다")
    void 표시가_없으면_여전히_제외된다() {
        assertFalse(AnnotationUtils.isComponent(PlainClass.class));
        assertTrue(AnnotationUtils.isComponent(MemoryMemberRepository.class));
    }

    @Test
    @DisplayName("스테레오타입 어노테이션 '자신'은 빈이 되지 않는다")
    void 어노테이션_타입_자체는_빈이_아니다() {
        // @CustomStereotype 자신도 @Service가 붙어 있어 isComponent는 true다.
        // 하지만 인스턴스화할 수 없으므로 스캐너의 타입 검사에서 걸러진다.
        assertTrue(AnnotationUtils.isComponent(CustomStereotype.class));
        assertFalse(new ComponentScanner().scan(STEREOTYPE_PACKAGE).contains(CustomStereotype.class));

        // Phase 1에서 만든 엣지 케이스도 그대로 유지되는지 확인
        assertFalse(new ComponentScanner().scan("com.minispring.sample")
                .contains(ComponentAnnotation.class));
    }

    @Test
    @DisplayName("실험: @Documented는 자기 자신으로 어노테이트되어 있다 — visited가 없으면 무한 재귀")
    void 어노테이션_그래프에는_순환이_실재한다() {
        // 이것이 재귀 탐색에 visited Set이 필요한 이유. 처음엔 넣지 않고 짰다가
        // StackOverflowError를 만나고 나서야 이유를 알았다.
        // Day 7의 빈 순환 탐지와 완전히 같은 문제를 어노테이션 도메인에서 다시 만난 것.
        assertTrue(Documented.class.isAnnotationPresent(Documented.class));

        // 방어가 되어 있으므로 JDK 어노테이션을 넣어도 무한 재귀에 빠지지 않고 그냥 false.
        assertFalse(AnnotationUtils.isComponent(Documented.class));
        assertFalse(AnnotationUtils.isComponent(Override.class));
    }
}
