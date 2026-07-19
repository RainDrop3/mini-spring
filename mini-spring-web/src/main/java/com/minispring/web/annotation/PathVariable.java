package com.minispring.web.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 경로에서 뽑아낸 변수를 이 파라미터에 바인딩한다.
 *
 * <pre>
 * &#64;RequestMapping("/users/{id}")
 * public String find(&#64;PathVariable Long id) { ... }     // GET /users/42 → id = 42L
 * </pre>
 *
 * <p>{@link #value()}를 비워두면 <b>파라미터 이름</b>을 쓴다. 그것이 가능한 이유는
 * 빌드에 {@code -parameters} 옵션이 켜져 있기 때문 — 없으면 이름이 {@code arg0}이 된다.
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
public @interface PathVariable {

    /** 경로 변수 이름. 비워두면 파라미터 이름을 쓴다. */
    String value() default "";
}
