package com.minispring.web.sample;

import com.minispring.web.HttpMethod;
import com.minispring.web.annotation.Controller;
import com.minispring.web.annotation.PathVariable;
import com.minispring.web.annotation.RequestMapping;

@Controller
public class HelloController {

    @RequestMapping("/hello")
    public String hello() {
        return "안녕하세요";
    }

    /** 정적 경로 — /users/{id}보다 우선해야 한다. */
    @RequestMapping("/users/me")
    public String me() {
        return "나";
    }

    @RequestMapping("/users/{id}")
    public String findUser(@PathVariable String id) {
        return "user " + id;
    }

    @RequestMapping(value = "/users/{userId}/posts/{postId}", method = HttpMethod.GET)
    public String findPost(@PathVariable String userId, @PathVariable String postId) {
        return userId + "/" + postId;
    }

    @RequestMapping(value = "/orders", method = HttpMethod.POST)
    public String createOrder() {
        return "created";
    }

    @RequestMapping(value = "/orders", method = HttpMethod.GET)
    public String listOrders() {
        return "list";
    }
}
