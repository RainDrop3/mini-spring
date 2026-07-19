package com.example.minispring;

import com.minispring.annotation.Repository;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public class MemoryMemberRepository implements MemberRepository {

    private final Map<Long, Member> store = Map.of(
            1L, new Member(1L, "kim", "kim@example.com"),
            2L, new Member(2L, "lee", "lee@example.com"),
            3L, new Member(3L, "kim", "kim2@example.com"));

    @Override
    public Optional<Member> findById(Long id) {
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public List<Member> findByName(String name) {
        return store.values().stream()
                .filter(member -> member.name().equals(name))
                .sorted((a, b) -> Long.compare(a.id(), b.id()))
                .toList();
    }

    @Override
    public List<Member> findAll() {
        return store.values().stream()
                .sorted((a, b) -> Long.compare(a.id(), b.id()))
                .toList();
    }
}
