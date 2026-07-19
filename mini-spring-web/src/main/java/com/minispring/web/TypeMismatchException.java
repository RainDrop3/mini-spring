package com.minispring.web;

/** 문자열을 파라미터 타입으로 바꿀 수 없을 때. */
public class TypeMismatchException extends BadRequestException {

    public TypeMismatchException(String name, String value, Class<?> targetType) {
        super("'" + name + "'의 값 \"" + value + "\"를 "
                + targetType.getSimpleName() + " 타입으로 바꿀 수 없습니다");
    }
}
