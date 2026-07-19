package com.minispring.web.annotation;

import com.minispring.web.HttpMethod;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 이 메서드가 처리할 요청 경로와 HTTP 메서드를 지정한다.
 *
 * <p>{@code @Target}이 METHOD인 이유: Phase 3은 <b>메서드 단위 매핑만</b> 지원한다.
 * 실제 Spring은 클래스에도 붙여 공통 접두 경로를 지정할 수 있지만(그리고 그 조합 규칙이
 * 꽤 복잡하다), 여기서는 범위를 좁혀 "경로 하나 → 메서드 하나"의 본질에 집중한다.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface RequestMapping {

    /** 경로 패턴. {@code /users/{id}}처럼 중괄호로 경로 변수를 표시한다. */
    String value();

    /** 허용할 HTTP 메서드. <b>비워두면 모든 메서드를 허용한다.</b> */
    HttpMethod[] method() default {};
}
