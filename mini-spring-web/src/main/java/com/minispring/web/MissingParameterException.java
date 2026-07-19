package com.minispring.web;

/** 필수 파라미터가 요청에 없을 때. */
public class MissingParameterException extends BadRequestException {

    public MissingParameterException(String kind, String name) {
        super("필수 " + kind + "가 없습니다: " + name);
    }
}
