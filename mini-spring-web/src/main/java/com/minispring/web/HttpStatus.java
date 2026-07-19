package com.minispring.web;

/**
 * 이 프레임워크가 사용하는 HTTP 상태 코드.
 *
 * <p>숫자만 쓰면 {@code 405}가 무엇인지 매번 찾아봐야 하고 오타가 조용히 통과한다.
 * enum으로 두면 이름이 곧 문서다.
 */
public enum HttpStatus {

    OK(200, "OK"),
    BAD_REQUEST(400, "Bad Request"),
    NOT_FOUND(404, "Not Found"),
    METHOD_NOT_ALLOWED(405, "Method Not Allowed"),
    INTERNAL_SERVER_ERROR(500, "Internal Server Error");

    private final int code;
    private final String reason;

    HttpStatus(int code, String reason) {
        this.code = code;
        this.reason = reason;
    }

    public int getCode() {
        return code;
    }

    public String getReason() {
        return reason;
    }
}
