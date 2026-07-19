package com.minispring.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 데이터 접근을 담당하는 빈임을 표시한다.
 * {@link Service}와 마찬가지로 {@link Component}를 메타 어노테이션으로 갖는 마커일 뿐이다.
 */
@Component
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface Repository {
    String value() default "";
}
