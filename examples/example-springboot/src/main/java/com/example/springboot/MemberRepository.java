package com.example.springboot;

import java.util.List;
import java.util.Optional;

/** mini-spring 쪽과 완전히 동일. */
public interface MemberRepository {

    Optional<Member> findById(Long id);

    List<Member> findByName(String name);

    List<Member> findAll();
}
