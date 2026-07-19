package com.example.springboot;

import org.springframework.stereotype.Service;

import java.util.List;

/** mini-spring 쪽과 import 한 줄만 다르다. */
@Service
public class MemberService {

    private final MemberRepository repository;

    public MemberService(MemberRepository repository) {
        this.repository = repository;
    }

    public Member findById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new MemberNotFoundException(id));
    }

    public List<Member> search(String name) {
        return name == null || name.isBlank() ? repository.findAll() : repository.findByName(name);
    }
}
