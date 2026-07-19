package com.example.minispring;

import java.util.List;

/**
 * 서비스 계층 인터페이스.
 * <p>
 * AOP를 적용하려면 필요하다 — JDK 동적 프록시는 인터페이스 기반이기 때문.
 * 실제 Spring은 CGLIB로 클래스 프록시도 만들 수 있어 이 인터페이스가 없어도 되지만,
 * "인터페이스에 의존하라"는 조언 자체는 여전히 유효하다.
 */
public interface MemberFinder {

    Member findById(Long id);

    List<Member> search(String name);
}
