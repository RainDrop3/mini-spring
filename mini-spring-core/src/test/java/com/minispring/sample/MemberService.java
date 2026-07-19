package com.minispring.sample;

import com.minispring.annotation.Component;

/**
 * 스캔 대상 — 생성자 주입을 받는 빈.
 * <p>
 * 생성자가 하나뿐이라 {@code @Autowired}를 붙이지 않아도 주입된다.
 * 필드를 {@code final}로 둘 수 있는 것이 생성자 주입의 이점 중 하나.
 */
@Component("memberService")
public class MemberService {

    private final MemberRepository repository;

    public MemberService(MemberRepository repository) {
        this.repository = repository;
    }

    public MemberRepository getRepository() {
        return repository;
    }

    public String hello() {
        return "hello";
    }

    public String findMember(Long id) {
        return repository.find(id);
    }
}
