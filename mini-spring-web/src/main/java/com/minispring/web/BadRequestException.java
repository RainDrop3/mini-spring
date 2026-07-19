package com.minispring.web;

/**
 * 요청이 잘못되어 처리할 수 없을 때 — 400으로 응답된다.
 *
 * <p>{@link UnsupportedParameterException}(500)과 구분하는 기준은
 * <b>누구의 잘못인가</b>다. 클라이언트가 값을 안 보냈거나 이상한 값을 보낸 것은 400,
 * 개발자가 프레임워크가 모르는 파라미터를 선언한 것은 500.
 */
public class BadRequestException extends RuntimeException {

    public BadRequestException(String message) {
        super(message);
    }
}
