package com.example.minispring;

/** 두 앱이 공유하는 도메인 모델(같은 내용을 각자 갖는다). */
public record Member(Long id, String name, String email) {
}
