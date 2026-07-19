package com.minispring.sample;

import com.minispring.annotation.Component;

/**
 * 스캔 대상 — 빈 이름을 명시한 경우.
 * Phase 1에서는 이름을 아직 쓰지 않지만, 어노테이션 속성이 읽히는지는 확인한다.
 */
@Component("memberService")
public class MemberService {

    public String hello() {
        return "hello";
    }
}
