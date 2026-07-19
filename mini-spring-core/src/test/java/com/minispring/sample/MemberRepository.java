package com.minispring.sample;

/**
 * 인터페이스 — @Component를 붙이지 않는다.
 * 빈으로 등록되는 것은 구현체이고, 조회는 이 타입으로 한다(타입 기반 다형 조회).
 */
public interface MemberRepository {
    String find(Long id);
}
