package com.minispring.web;

/**
 * 같은 요청을 처리하겠다는 핸들러가 둘 이상일 때 — 기동 시점에 터진다.
 *
 * <p>컨테이너가 임의로 하나를 고르면 어느 쪽이 실행될지 코드만 봐서는 알 수 없게 된다.
 * Phase 2에서 {@code @Autowired} 생성자가 둘일 때 예외를 던진 것과 같은 판단이다 —
 * <b>모호하면 추측하지 않고 되묻는다.</b>
 */
public class AmbiguousMappingException extends RuntimeException {

    public AmbiguousMappingException(RequestMappingInfo info,
                                     HandlerMethod existing, HandlerMethod attempted) {
        super("같은 요청에 대한 매핑이 중복되었습니다: " + info
                + " → " + existing + " 와 " + attempted);
    }
}
