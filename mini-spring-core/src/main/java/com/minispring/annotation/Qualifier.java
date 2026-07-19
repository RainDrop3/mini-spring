package com.minispring.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 주입받을 빈을 <b>이름으로 지목한다.</b>
 *
 * <p>자바의 타입 시스템은 "MemberRepository 구현체"까지만 구분하고
 * "그 중 어느 것"은 표현하지 못한다. Phase 1에서 만난 {@code NoUniqueBeanException}은
 * 설계 미비가 아니라 <b>타입 기반 DI의 본질적 한계</b>였다.
 * {@code @Qualifier}는 그 위에 <b>이름이라는 두 번째 좌표축</b>을 얹는 장치다.
 *
 * <p>{@code @Target}에 PARAMETER가 있는 이유: 생성자 주입에서는 파라미터마다
 * 다른 구현체를 지목할 수 있어야 한다.
 */
@Target({ElementType.PARAMETER, ElementType.CONSTRUCTOR, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface Qualifier {
    String value();
}
