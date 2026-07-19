package com.example.minispring;

import com.minispring.annotation.Service;

import java.util.List;

@Service
public class MemberService {

    private final MemberRepository repository;

    // 생성자가 하나뿐이라 @Autowired 생략 가능 (Spring 4.3+와 같은 규칙)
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
