package com.minispring.web;

/**
 * 한 컨트롤러 안에서 같은 예외 타입을 처리하겠다는 메서드가 둘 이상일 때 — 기동 시점에 터진다.
 * <p>
 * {@link AmbiguousMappingException}과 같은 판단이다. 모호하면 추측하지 않고 되묻는다.
 */
public class AmbiguousExceptionHandlerException extends RuntimeException {

    public AmbiguousExceptionHandlerException(Class<?> exceptionType,
                                              HandlerMethod existing, HandlerMethod attempted) {
        super("같은 예외 타입에 대한 @ExceptionHandler가 중복되었습니다: "
                + exceptionType.getSimpleName() + " → " + existing + " 와 " + attempted);
    }
}
