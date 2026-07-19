package com.example.springboot;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * mini-spring 쪽과의 차이는 딱 두 가지다.
 *
 * <ol>
 *   <li>{@code @RestController} = {@code @Controller} + {@code @ResponseBody}.
 *       메타 어노테이션의 합성 — Day 8에서 만든 그 구조다.</li>
 *   <li><b>{@code format()} 메서드가 없다.</b> 객체를 그대로 반환하면
 *       {@code HttpMessageConverter}가 JSON으로 직렬화한다.
 *       mini-spring에는 그 단계가 없어서 손으로 문자열을 만들어야 했다.</li>
 * </ol>
 *
 * <p>{@code @GetMapping}은 {@code @RequestMapping(method = GET)}의 축약형이며
 * 이것 역시 메타 어노테이션이다.
 */
@RestController
public class MemberController {

    private final MemberService service;

    public MemberController(MemberService service) {
        this.service = service;
    }

    @GetMapping("/members/{id}")
    public Member findById(@PathVariable Long id) {
        return service.findById(id);
    }

    @GetMapping("/members")
    public List<Member> search(@RequestParam(required = false) String name) {
        return service.search(name);
    }

    @ExceptionHandler(MemberNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public String handleNotFound(MemberNotFoundException e) {
        return e.getMessage();
    }
}
