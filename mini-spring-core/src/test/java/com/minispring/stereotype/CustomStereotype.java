package com.minispring.stereotype;

import com.minispring.annotation.Service;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 2단계 메타 어노테이션: {@code @CustomStereotype → @Service → @Component}.
 * 재귀 탐색이 한 단계에서 멈추지 않는지 확인하기 위한 것.
 */
@Service
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface CustomStereotype {
}
