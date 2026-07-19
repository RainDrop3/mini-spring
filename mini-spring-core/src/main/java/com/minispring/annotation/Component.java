package com.minispring.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 컨테이너가 관리할 빈(bean)임을 표시하는 마커 어노테이션.
 * <p>
 * 어노테이션 자체는 아무 동작도 하지 않는다. 동작은 이것을 <b>읽는 쪽</b>
 * ({@code ComponentScanner} → {@code BeanFactory})이 만든다.
 *
 * <p>{@link Retention}이 {@link RetentionPolicy#RUNTIME}이어야만
 * 리플렉션으로 조회할 수 있다. CLASS(기본값)로 두면 클래스 파일에는 기록되지만
 * JVM이 런타임에 노출하지 않아 컨테이너가 어노테이션을 볼 수 없다.
 * Spring의 모든 어노테이션이 RUNTIME인 이유.
 *
 * <p>{@link Target}이 TYPE인 것은 "클래스/인터페이스에만 붙일 수 있다"는 제약이다.
 * (@Autowired가 CONSTRUCTOR/FIELD/METHOD인 것과 대비)
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface Component {

    /**
     * 빈 이름. 비워두면 컨테이너가 클래스 이름으로부터 유도한다.
     * (Phase 1은 타입 기반 조회만 지원하므로 아직 사용하지 않지만,
     * Spring과 동일한 시그니처를 미리 맞춰둔다.)
     */
    String value() default "";
}
