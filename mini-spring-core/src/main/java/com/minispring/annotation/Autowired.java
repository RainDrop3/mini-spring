package com.minispring.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 컨테이너가 이 생성자로 빈을 만들고, 파라미터를 의존성으로 주입하도록 지시한다.
 *
 * <p><b>{@code @Target}이 CONSTRUCTOR뿐인 이유</b>: 실제 Spring의 {@code @Autowired}는
 * FIELD/METHOD/PARAMETER에도 붙일 수 있지만, mini-spring은 생성자 주입만 지원한다.
 * 지원하지 않는 위치에 붙은 것을 런타임에 조용히 무시하는 대신
 * <b>컴파일 단계에서 막는다</b> — 어노테이션의 {@code @Target}은 문서가 아니라 제약이다.
 *
 * <p>생성자가 하나뿐이면 이 어노테이션을 <b>생략해도</b> 주입된다
 * ({@link com.minispring.context.ConstructorResolver} 참조). 특별 대우가 아니라
 * 고를 것이 하나뿐이라 모호하지 않기 때문이다. Spring 4.3부터의 동작과 같다.
 */
@Target(ElementType.CONSTRUCTOR)
@Retention(RetentionPolicy.RUNTIME)
public @interface Autowired {

    /**
     * 주입 대상이 없을 때 실패시킬지 여부. Spring과 시그니처를 맞춰두지만
     * Phase 2에서는 항상 필수({@code true})로 다룬다.
     */
    boolean required() default true;
}
