package com.minispring.context;

import com.minispring.annotation.Autowired;
import com.minispring.sample.MemberRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Day 5 — 생성자 선택 규칙 검증.
 * <p>
 * 아직 주입은 하지 않는다. "무엇으로 만들 것인가"만 고른다.
 */
class ConstructorResolverTest {

    private final ConstructorResolver resolver = new ConstructorResolver();

    @Test
    @DisplayName("규칙 1: @Autowired가 붙은 생성자를 고른다 — 다른 생성자가 있어도")
    void autowired가_붙은_생성자를_고른다() {
        Constructor<?> chosen = resolver.resolve(AnnotatedAmongMany.class);

        assertArrayEquals(new Class<?>[]{MemberRepository.class}, chosen.getParameterTypes());
    }

    @Test
    @DisplayName("규칙 1: @Autowired가 2개면 예외 — 컨테이너가 임의로 고르지 않는다")
    void autowired가_둘이면_예외() {
        NoSuitableConstructorException e = assertThrows(NoSuitableConstructorException.class,
                () -> resolver.resolve(TwoAnnotated.class));

        assertTrue(e.getMessage().contains("2개"));
    }

    @Test
    @DisplayName("규칙 2: 생성자가 하나뿐이면 @Autowired 없이도 그것을 고른다")
    void 단일_생성자는_어노테이션이_없어도_선택된다() {
        // Spring 4.3+의 동작. 특별 대우가 아니라 고를 것이 하나뿐이라 모호하지 않은 것.
        Constructor<?> chosen = resolver.resolve(SingleConstructorWithDependency.class);

        assertArrayEquals(new Class<?>[]{MemberRepository.class}, chosen.getParameterTypes());
    }

    @Test
    @DisplayName("규칙 2: 암묵적 기본 생성자도 '생성자 1개'에 해당한다")
    void 기본_생성자만_있는_경우() {
        Constructor<?> chosen = resolver.resolve(NoExplicitConstructor.class);

        assertEquals(0, chosen.getParameterCount());
    }

    @Test
    @DisplayName("규칙 3: 생성자가 여럿이고 표시가 없으면 기본 생성자로 물러선다")
    void 표시가_없으면_기본_생성자() {
        Constructor<?> chosen = resolver.resolve(ManyWithDefault.class);

        assertEquals(0, chosen.getParameterCount());
    }

    @Test
    @DisplayName("규칙 3: 생성자가 여럿인데 표시도 기본 생성자도 없으면 예외")
    void 고를_수_없으면_예외() {
        NoSuitableConstructorException e = assertThrows(NoSuitableConstructorException.class,
                () -> resolver.resolve(ManyWithoutDefault.class));

        assertTrue(e.getMessage().contains("기본 생성자도 없습니다"));
    }

    @Test
    @DisplayName("private 생성자도 선택되고 호출 가능한 상태로 반환된다")
    void private_생성자도_고른다() throws Exception {
        Constructor<?> chosen = resolver.resolve(PrivateOnly.class);

        assertTrue(chosen.canAccess(null));
        assertTrue(chosen.newInstance() instanceof PrivateOnly);
    }

    // --- 픽스처 ---

    static class NoExplicitConstructor {
    }

    static class SingleConstructorWithDependency {
        SingleConstructorWithDependency(MemberRepository repository) {
        }
    }

    static class AnnotatedAmongMany {
        AnnotatedAmongMany() {
        }

        @Autowired
        AnnotatedAmongMany(MemberRepository repository) {
        }
    }

    static class TwoAnnotated {
        @Autowired
        TwoAnnotated() {
        }

        @Autowired
        TwoAnnotated(MemberRepository repository) {
        }
    }

    static class ManyWithDefault {
        ManyWithDefault() {
        }

        ManyWithDefault(MemberRepository repository) {
        }
    }

    static class ManyWithoutDefault {
        ManyWithoutDefault(MemberRepository repository) {
        }

        ManyWithoutDefault(String name) {
        }
    }

    static class PrivateOnly {
        private PrivateOnly() {
        }
    }
}
