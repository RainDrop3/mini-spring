package com.minispring.web.annotation;

import com.minispring.annotation.Component;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * HTTP 요청을 처리하는 빈임을 표시한다.
 *
 * <p><b>컨트롤러는 특별한 종류의 객체가 아니다.</b> {@link Component}를 메타 어노테이션으로
 * 가진 평범한 빈일 뿐이고, 컨테이너 입장에서는 다른 빈과 조금도 다르지 않다.
 * 다른 것은 <b>읽는 쪽</b>이다 — 웹 계층이 이 표시를 보고 요청 매핑 테이블을 만든다.
 *
 * <p>Phase 2 Day 8에 만든 메타 어노테이션 재귀 탐색이 아무 수정 없이 이 어노테이션을 인식한다.
 */
@Component
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface Controller {
    String value() default "";
}
