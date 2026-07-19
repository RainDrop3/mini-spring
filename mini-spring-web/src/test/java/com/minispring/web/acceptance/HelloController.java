package com.minispring.web.acceptance;

import com.minispring.web.HttpMethod;
import com.minispring.web.HttpStatus;
import com.minispring.web.annotation.Controller;
import com.minispring.web.annotation.ExceptionHandler;
import com.minispring.web.annotation.RequestMapping;
import com.minispring.web.annotation.RequestParam;
import com.minispring.web.annotation.ResponseStatus;

/** Phase 3 계획서의 M3 완료 기준에 적힌 컨트롤러 그대로. */
@Controller
public class HelloController {

    @RequestMapping(value = "/hello", method = HttpMethod.GET)
    public String hello(@RequestParam String name) {
        if (name.isBlank()) {
            throw new IllegalArgumentException("이름이 필요합니다");
        }
        return "Hello, " + name;
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public String handle(IllegalArgumentException e) {
        return "오류: " + e.getMessage();
    }
}
