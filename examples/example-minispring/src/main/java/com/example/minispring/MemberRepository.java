package com.example.minispring;

import java.util.List;
import java.util.Optional;

public interface MemberRepository {

    Optional<Member> findById(Long id);

    List<Member> findByName(String name);

    List<Member> findAll();
}
