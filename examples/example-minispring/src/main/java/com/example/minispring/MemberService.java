package com.example.minispring;

import com.minispring.annotation.LogExecutionTime;
import com.minispring.annotation.Service;

import java.util.List;

/**
 * 계획서 2장 "(선택) AOP" 시연.
 * <p>
 * {@code @LogExecutionTime} 하나로 모든 메서드의 실행 시간이 측정된다.
 * 이 클래스 안에는 측정 코드가 한 줄도 없다 — 동적 프록시가 바깥에서 덧씌운다.
 * 인터페이스({@link MemberFinder})를 구현하는 이유도 그것이다: JDK 동적 프록시는 인터페이스 기반.
 */
@Service
@LogExecutionTime
public class MemberService implements MemberFinder {

    private final MemberRepository repository;

    // 생성자가 하나뿐이라 @Autowired 생략 가능 (Spring 4.3+와 같은 규칙)
    public MemberService(MemberRepository repository) {
        this.repository = repository;
    }

    @Override
    public Member findById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new MemberNotFoundException(id));
    }

    @Override
    public List<Member> search(String name) {
        return name == null || name.isBlank() ? repository.findAll() : repository.findByName(name);
    }
}
