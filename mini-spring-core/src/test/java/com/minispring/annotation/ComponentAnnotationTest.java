package com.minispring.annotation;

import com.minispring.sample.MemberService;
import com.minispring.sample.MemoryMemberRepository;
import com.minispring.sample.PlainClass;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Day 2 — @Component 어노테이션 정의 검증.
 */
class ComponentAnnotationTest {

    @Test
    @DisplayName("리플렉션으로 @Component 부착 여부를 판별한다")
    void component_부착_여부_판별() {
        assertTrue(MemoryMemberRepository.class.isAnnotationPresent(Component.class));
        assertTrue(MemberService.class.isAnnotationPresent(Component.class));
        assertFalse(PlainClass.class.isAnnotationPresent(Component.class));
    }

    @Test
    @DisplayName("어노테이션 속성값(value)을 읽을 수 있다")
    void 어노테이션_속성값_조회() {
        Component onService = MemberService.class.getAnnotation(Component.class);
        assertNotNull(onService);
        assertEquals("memberService", onService.value());

        // 값을 지정하지 않으면 default("")가 돌아온다 → 컨테이너가 이름을 유도해야 한다는 신호
        assertEquals("", MemoryMemberRepository.class.getAnnotation(Component.class).value());
    }

    @Test
    @DisplayName("@Component는 RUNTIME 유지 정책을 갖는다")
    void retention_정책_확인() {
        Retention retention = Component.class.getAnnotation(Retention.class);
        assertNotNull(retention);
        assertEquals(RetentionPolicy.RUNTIME, retention.value());

        Target target = Component.class.getAnnotation(Target.class);
        assertNotNull(target);
        assertEquals(1, target.value().length);
        assertEquals(ElementType.TYPE, target.value()[0]);
    }

    @Test
    @DisplayName("실험: @Retention(CLASS)이면 클래스 파일엔 남지만 리플렉션으로는 보이지 않는다")
    void retention_class는_리플렉션에_노출되지_않는다() {
        // 소스에는 분명히 @ClassRetained가 붙어 있는데도 false가 나온다.
        // → RUNTIME이 아니면 컨테이너는 어노테이션의 존재조차 알 수 없다.
        //    (javap -v 로 클래스 파일을 열어보면 RuntimeInvisibleAnnotations 로는 기록되어 있다)
        assertFalse(RetentionExperiment.class.isAnnotationPresent(ClassRetained.class));
        assertEquals(0, RetentionExperiment.class.getDeclaredAnnotations().length);

        // 대조군: 같은 위치에 RUNTIME 어노테이션을 붙이면 보인다.
        assertTrue(RuntimeExperiment.class.isAnnotationPresent(Component.class));
    }

    @ClassRetained
    static class RetentionExperiment {
    }

    @Component
    static class RuntimeExperiment {
    }
}
