package com.minispring.sample.edge;

import com.minispring.annotation.Component;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

/**
 * @Component가 붙은 어노테이션 타입.
 * <p>
 * 실제 Spring의 @Service/@Repository가 바로 이 형태(메타 어노테이션)다.
 * Phase 1은 메타 어노테이션을 해석하지 않으므로, 이 타입 자체는 빈이 되면 안 된다.
 * (@Target(TYPE)에는 어노테이션 선언도 포함되므로 문법적으로는 부착이 가능하다.)
 */
@Component
@Retention(RetentionPolicy.RUNTIME)
public @interface ComponentAnnotation {
}
