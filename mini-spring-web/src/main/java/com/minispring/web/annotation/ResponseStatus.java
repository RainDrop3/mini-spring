package com.minispring.web.annotation;

import com.minispring.web.HttpStatus;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 이 메서드의 응답 상태 코드를 지정한다.
 *
 * <p>{@code HttpResponse}를 직접 반환해도 되지만, 상태 코드만 바꾸고 싶은데
 * 본문 문자열을 감싸는 코드를 매번 쓰는 것은 번거롭다.
 * <b>흔한 경우를 짧게 쓰기 위한 장치</b>이지 새로운 기능은 아니다.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface ResponseStatus {
    HttpStatus value();
}
