package com.minispring.context;

/**
 * 컨테이너 관련 예외의 최상위 타입.
 * <p>
 * 체크 예외가 아닌 <b>런타임 예외</b>로 둔다. 빈 조회 실패는 대부분 설정 실수(복구 불가능)라
 * 호출부에 try-catch를 강요할 이유가 없기 때문 — Spring의 예외 계층도 같은 판단을 따른다.
 */
public class BeansException extends RuntimeException {

    public BeansException(String message) {
        super(message);
    }

    public BeansException(String message, Throwable cause) {
        super(message, cause);
    }
}
