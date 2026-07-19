package com.minispring.context;

import com.minispring.annotation.Component;
import com.minispring.annotation.Primary;
import com.minispring.annotation.Qualifier;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Day 8 — 후보가 여럿일 때의 해소 규칙 검증.
 * <p>
 * Phase 1에서 {@code NoUniqueBeanException}으로 미뤄둔 빚을 갚는 자리.
 */
class BeanResolutionTest {

    // --- 빈 이름 ---

    @Test
    @DisplayName("빈 이름은 클래스 이름의 첫 글자를 소문자로 바꾼 것")
    void 기본_빈_이름() {
        assertEquals("plainNamed", BeanNameGenerator.generate(PlainNamed.class));
    }

    @Test
    @DisplayName("@Component에 값을 주면 그것이 빈 이름")
    void 지정한_빈_이름() {
        assertEquals("커스텀이름", BeanNameGenerator.generate(ExplicitlyNamed.class));
    }

    @Test
    @DisplayName("앞 두 글자가 대문자면 소문자로 바꾸지 않는다 — URLParser는 URLParser")
    void 약어는_그대로_둔다() {
        // 자바빈 관례(java.beans.Introspector.decapitalize)와 같은 규칙.
        // uRLParser로 바꿔놓으면 아무도 이름을 예측할 수 없기 때문.
        assertEquals("URLParser", BeanNameGenerator.generate(URLParser.class));
        assertEquals("memberService", BeanNameGenerator.generate(MemberService.class));

        // 처음엔 "aBean"을 기대했다가 틀렸다. 규칙은 "약어처럼 보이면"이 아니라
        // 문자 그대로 "앞 두 글자가 대문자면"이다 — 두 글자만 연속이어도 적용된다.
        // JDK의 Introspector.decapitalize("ABean")도 "ABean"을 돌려준다.
        assertEquals("ABean", BeanNameGenerator.generate(ABean.class));

        // 한 글자짜리는 두 번째 글자가 없으므로 규칙이 적용되지 않는다.
        assertEquals("a", BeanNameGenerator.generate(A.class));
    }

    @Test
    @DisplayName("이름으로 빈을 조회할 수 있다")
    void 이름으로_조회() {
        BeanFactory factory = new BeanFactory(Set.of(FastEngine.class, SlowEngine.class));

        assertInstanceOf(FastEngine.class, factory.getBean("fastEngine", Engine.class));
        assertInstanceOf(SlowEngine.class, factory.getBean("slowEngine", Engine.class));
    }

    @Test
    @DisplayName("없는 이름으로 조회하면 NoSuchBeanException")
    void 없는_이름으로_조회() {
        BeanFactory factory = new BeanFactory(Set.of(FastEngine.class));

        NoSuchBeanException e = assertThrows(NoSuchBeanException.class,
                () -> factory.getBean("없는이름", Engine.class));
        assertTrue(e.getMessage().contains("없는이름"));
    }

    // --- @Primary ---

    @Test
    @DisplayName("후보가 여럿이어도 @Primary가 하나면 그것이 선택된다")
    void primary로_해소된다() {
        BeanFactory factory = new BeanFactory(Set.of(PrimaryEngine.class, SlowEngine.class));

        assertInstanceOf(PrimaryEngine.class, factory.getBean(Engine.class));
    }

    @Test
    @DisplayName("@Primary가 둘이면 예외 — 기본값은 하나여야 한다")
    void primary가_둘이면_예외() {
        BeanFactory factory = new BeanFactory(
                Set.of(PrimaryEngine.class, AnotherPrimaryEngine.class));

        NoUniqueBeanException e = assertThrows(NoUniqueBeanException.class,
                () -> factory.getBean(Engine.class));
        assertTrue(e.getMessage().contains("@Primary가 여럿"));
    }

    @Test
    @DisplayName("@Primary도 @Qualifier도 없으면 여전히 NoUniqueBeanException")
    void 아무_표시도_없으면_예외() {
        BeanFactory factory = new BeanFactory(Set.of(FastEngine.class, SlowEngine.class));

        NoUniqueBeanException e = assertThrows(NoUniqueBeanException.class,
                () -> factory.getBean(Engine.class));
        assertTrue(e.getMessage().contains("@Primary로 기본값을 정하거나"));
    }

    // --- @Qualifier ---

    @Test
    @DisplayName("@Qualifier로 주입받을 구현체를 지목한다")
    void qualifier로_주입받는다() {
        BeanFactory factory = new BeanFactory(
                Set.of(FastEngine.class, SlowEngine.class, PicksSlow.class));

        assertInstanceOf(SlowEngine.class, factory.getBean(PicksSlow.class).engine);
    }

    @Test
    @DisplayName("@Qualifier가 @Primary를 이긴다 — 소비자의 지목이 제공자의 기본값보다 강하다")
    void qualifier가_primary를_이긴다() {
        BeanFactory factory = new BeanFactory(
                Set.of(PrimaryEngine.class, SlowEngine.class, PicksSlow.class));

        // 타입만 보면 @Primary가 붙은 PrimaryEngine이 기본값이지만,
        // 사용 지점에서 slowEngine을 콕 집었으므로 그쪽이 이긴다.
        assertInstanceOf(SlowEngine.class, factory.getBean(PicksSlow.class).engine);
        assertInstanceOf(PrimaryEngine.class, factory.getBean(Engine.class));
    }

    @Test
    @DisplayName("파라미터마다 다른 구현체를 지목할 수 있다")
    void 파라미터마다_다르게_지목한다() {
        BeanFactory factory = new BeanFactory(
                Set.of(FastEngine.class, SlowEngine.class, PicksBoth.class));

        PicksBoth bean = factory.getBean(PicksBoth.class);

        assertInstanceOf(FastEngine.class, bean.fast);
        assertInstanceOf(SlowEngine.class, bean.slow);
        assertSame(factory.getBean("fastEngine", Engine.class), bean.fast);
    }

    @Test
    @DisplayName("없는 이름을 @Qualifier로 지목하면 주입 실패로 기동이 막힌다")
    void 없는_이름을_지목하면_실패() {
        UnsatisfiedDependencyException e = assertThrows(UnsatisfiedDependencyException.class,
                () -> new BeanFactory(Set.of(FastEngine.class, PicksMissing.class)));

        assertTrue(e.getMessage().contains("없는엔진"));
    }

    // --- Phase 1 규칙 유지 ---

    @Test
    @DisplayName("정확히 일치하는 타입이 있으면 여전히 그것이 우선한다")
    void 정확_일치_우선_규칙은_유지된다() {
        BeanFactory factory = new BeanFactory(Set.of(BaseBean.class, SubBean.class));

        // 후보는 둘(BaseBean, SubBean)이지만 BaseBean을 콕 집어 요청했으므로 그것을 준다.
        assertInstanceOf(BaseBean.class, factory.getBean(BaseBean.class));
        assertEquals(BaseBean.class, factory.getBean(BaseBean.class).getClass());
    }

    // --- 픽스처 ---

    @Component
    static class PlainNamed {
    }

    @Component("커스텀이름")
    static class ExplicitlyNamed {
    }

    @Component
    static class URLParser {
    }

    @Component
    static class ABean {
    }

    @Component
    static class A {
    }

    @Component
    static class MemberService {
    }

    interface Engine {
    }

    @Component
    static class FastEngine implements Engine {
    }

    @Component
    static class SlowEngine implements Engine {
    }

    @Component
    @Primary
    static class PrimaryEngine implements Engine {
    }

    @Component
    @Primary
    static class AnotherPrimaryEngine implements Engine {
    }

    @Component
    static class PicksSlow {
        final Engine engine;

        PicksSlow(@Qualifier("slowEngine") Engine engine) {
            this.engine = engine;
        }
    }

    @Component
    static class PicksBoth {
        final Engine fast;
        final Engine slow;

        PicksBoth(@Qualifier("fastEngine") Engine fast, @Qualifier("slowEngine") Engine slow) {
            this.fast = fast;
            this.slow = slow;
        }
    }

    @Component
    static class PicksMissing {
        PicksMissing(@Qualifier("없는엔진") Engine engine) {
        }
    }

    @Component
    static class BaseBean {
    }

    @Component
    static class SubBean extends BaseBean {
    }
}
