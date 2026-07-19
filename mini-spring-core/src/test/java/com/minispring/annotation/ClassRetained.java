package com.minispring.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 실험용 — @Component와 모든 것이 같지만 {@link RetentionPolicy#CLASS}인 어노테이션.
 * 리플렉션으로 조회되지 않는다는 것을 테스트로 증명하기 위해 존재한다.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.CLASS)
public @interface ClassRetained {
}
