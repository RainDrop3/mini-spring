package com.minispring.web.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 이 메서드가 처리할 예외 타입을 지정한다.
 *
 * <pre>
 * &#64;ExceptionHandler(IllegalArgumentException.class)
 * &#64;ResponseStatus(HttpStatus.BAD_REQUEST)
 * public String handle(IllegalArgumentException e) { return "오류: " + e.getMessage(); }
 * </pre>
 *
 * <p><b>관심사의 분리</b>: 컨트롤러 메서드는 정상 흐름만 쓰고, 예외 처리는 이쪽으로 빠진다.
 * 핸들러마다 try-catch를 복사하지 않아도 된다.
 *
 * <p><b>적용 범위는 같은 컨트롤러 안</b>이다. 다른 컨트롤러에서 난 예외는 잡지 않는다 —
 * 실제 Spring도 그렇고, 그래서 여러 컨트롤러에 공통 적용하려면 {@code @ControllerAdvice}가
 * 필요하다. (mini-spring은 구현하지 않는다)
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface ExceptionHandler {

    /** 처리할 예외 타입들. 하위 타입도 함께 잡힌다. */
    Class<? extends Throwable>[] value();
}
