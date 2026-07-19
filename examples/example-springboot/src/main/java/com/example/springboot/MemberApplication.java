package com.example.springboot;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * mini-spring 쪽 {@code MemberApplication}과 비교할 것.
 *
 * <p>거기서는 컨테이너 기동·웹 서버 기동·포트 지정·종료 훅을 손으로 썼다.
 * 여기서는 {@code run()} 한 줄이다. <b>그 한 줄이 대신하는 일의 목록</b>이
 * 자동 설정(auto-configuration)의 정체다.
 */
@SpringBootApplication
public class MemberApplication {

    public static void main(String[] args) {
        SpringApplication.run(MemberApplication.class, args);
    }
}
