package com.minispring.web.sample;

import com.minispring.annotation.Service;

/** 컨트롤러가 주입받는 평범한 빈 — 웹 계층도 DI를 그대로 쓴다. */
@Service
public class GreetingService {

    public String greet(String name) {
        return "Hello, " + name;
    }
}
