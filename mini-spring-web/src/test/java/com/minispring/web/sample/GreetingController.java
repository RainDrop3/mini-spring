package com.minispring.web.sample;

import com.minispring.web.annotation.Controller;
import com.minispring.web.annotation.RequestMapping;

/** 컨트롤러도 그냥 빈이므로 생성자 주입을 받는다 (Phase 2의 DI가 그대로 동작). */
@Controller
public class GreetingController {

    private final GreetingService service;

    public GreetingController(GreetingService service) {
        this.service = service;
    }

    @RequestMapping("/greet")
    public String greet() {
        return service.greet("kim");
    }

    public GreetingService getService() {
        return service;
    }
}
