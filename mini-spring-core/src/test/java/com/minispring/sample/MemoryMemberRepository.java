package com.minispring.sample;

import com.minispring.annotation.Component;

/** 스캔 대상 — 인터페이스 구현체. */
@Component
public class MemoryMemberRepository implements MemberRepository {

    @Override
    public String find(Long id) {
        return "member-" + id;
    }
}
