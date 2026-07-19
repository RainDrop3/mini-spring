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
import java.util.stream.Collectors;

@Controller
public class MemberController {

    private final MemberService service;

    public MemberController(MemberService service) {
        this.service = service;
    }

    @RequestMapping(value = "/members/{id}", method = HttpMethod.GET)
    public String findById(@PathVariable Long id) {
        return format(service.findById(id));
    }

    @RequestMapping(value = "/members", method = HttpMethod.GET)
    public String search(@RequestParam(required = false) String name) {
        List<Member> members = service.search(name);
        return members.stream().map(MemberController::format).collect(Collectors.joining("\n"));
    }

    @ExceptionHandler(MemberNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public String handleNotFound(MemberNotFoundException e) {
        return e.getMessage();
    }

    /**
     * mini-spring에는 JSON 직렬화가 없으므로 손으로 문자열을 만든다.
     * Spring Boot 쪽에서는 이 메서드에 해당하는 코드가 아예 없다 —
     * 객체를 그대로 반환하면 HttpMessageConverter가 JSON으로 바꿔준다.
     */
    private static String format(Member member) {
        return "{\"id\":" + member.id()
                + ",\"name\":\"" + member.name()
                + "\",\"email\":\"" + member.email() + "\"}";
    }
}
