package com.minispring.web.binding;

import com.minispring.web.annotation.Controller;
import com.minispring.web.annotation.PathVariable;
import com.minispring.web.annotation.RequestMapping;
import com.minispring.web.annotation.RequestParam;

/** Day 11 인자 바인딩 테스트용 컨트롤러. */
@Controller
public class BindingController {

    @RequestMapping("/users/{id}")
    public String findUser(@PathVariable Long id) {
        return "user:" + id + ":" + id.getClass().getSimpleName();
    }

    /** 이름을 명시하는 경우 — 파라미터 이름과 달라도 된다. */
    @RequestMapping("/posts/{postId}")
    public String findPost(@PathVariable("postId") String identifier) {
        return "post:" + identifier;
    }

    @RequestMapping("/users/{userId}/posts/{postId}")
    public String findUserPost(@PathVariable int userId, @PathVariable int postId) {
        return userId + "/" + postId;
    }

    @RequestMapping("/search")
    public String search(@RequestParam String q) {
        return "q=" + q;
    }

    @RequestMapping("/page")
    public String page(@RequestParam(defaultValue = "10") int size,
                       @RequestParam(defaultValue = "true") boolean asc) {
        return size + ":" + asc;
    }

    @RequestMapping("/optional")
    public String optional(@RequestParam(required = false) String note) {
        return "note=" + note;
    }

    @RequestMapping("/level")
    public String level(@RequestParam Level level) {
        return "level=" + level;
    }

    /** 경로 변수와 쿼리 파라미터를 함께 받는다. */
    @RequestMapping("/users/{id}/greet")
    public String greet(@PathVariable Long id, @RequestParam String name) {
        return name + "님(" + id + ") 안녕하세요";
    }

    /** 패턴에 없는 변수 이름 — 개발자 실수이므로 500이어야 한다. */
    @RequestMapping("/broken/{id}")
    public String broken(@PathVariable("nope") String value) {
        return value;
    }

    public enum Level {
        LOW, HIGH
    }
}
