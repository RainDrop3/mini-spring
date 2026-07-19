package com.example.minispring;

import com.minispring.web.HttpMethod;
import com.minispring.web.HttpStatus;
import com.minispring.web.annotation.Controller;
import com.minispring.web.annotation.ExceptionHandler;
import com.minispring.web.annotation.PathVariable;
import com.minispring.web.annotation.RequestMapping;
import com.minispring.web.annotation.RequestParam;
import com.minispring.web.annotation.ResponseStatus;

import java.util.List;

@Controller
public class MemberController {

    private final MemberFinder service;

    // 인터페이스로 주입받는다 — MemberService는 AOP 프록시로 감싸여 있다
    public MemberController(MemberFinder service) {
        this.service = service;
    }

    // 객체를 그대로 반환하면 JsonSerializer가 JSON으로 바꾼다.
    // (Phase 4에서 간단 JSON을 구현하기 전에는 여기에 문자열을 손으로 조립하는
    //  format() 메서드가 있었다 — Spring Boot 쪽에는 없던 코드였다.)

    @RequestMapping(value = "/members/{id}", method = HttpMethod.GET)
    public Member findById(@PathVariable Long id) {
        return service.findById(id);
    }

    @RequestMapping(value = "/members", method = HttpMethod.GET)
    public List<Member> search(@RequestParam(required = false) String name) {
        return service.search(name);
    }

    @ExceptionHandler(MemberNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public String handleNotFound(MemberNotFoundException e) {
        return e.getMessage();
    }
}
