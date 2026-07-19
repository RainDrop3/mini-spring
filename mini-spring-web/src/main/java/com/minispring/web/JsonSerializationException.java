package com.minispring.web;

/** 객체를 JSON으로 바꾸지 못했을 때 (순환 참조, getter 호출 실패 등). */
public class JsonSerializationException extends RuntimeException {

    public JsonSerializationException(String message) {
        super(message);
    }

    public JsonSerializationException(String message, Throwable cause) {
        super(message, cause);
    }
}
