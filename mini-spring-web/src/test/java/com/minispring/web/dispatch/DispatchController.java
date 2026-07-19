package com.minispring.web.dispatch;

import com.minispring.web.HttpMethod;
import com.minispring.web.HttpRequest;
import com.minispring.web.HttpResponse;
import com.minispring.web.HttpStatus;
import com.minispring.web.annotation.Controller;
import com.minispring.web.annotation.RequestMapping;

/**
 * Day 10 디스패처 테스트용 컨트롤러.
 * 인자 바인딩은 Day 11이므로 인자가 없거나 HttpRequest를 받는 핸들러만 둔다.
 */
@Controller
public class DispatchController {

    @RequestMapping("/hello")
    public String hello() {
        return "안녕하세요";
    }

    @RequestMapping(value = "/orders", method = HttpMethod.GET)
    public String listOrders() {
        return "주문 목록";
    }

    @RequestMapping(value = "/orders", method = HttpMethod.POST)
    public String createOrder() {
        return "주문 생성됨";
    }

    /** 요청 객체 자체를 받는 핸들러 — Day 10이 지원하는 유일한 파라미터 타입. */
    @RequestMapping("/echo")
    public String echo(HttpRequest request) {
        return request.getMethod() + " " + request.getPath();
    }

    /** 실제 HTTP를 거쳐 쿼리 파라미터가 도달하는지 확인하기 위한 핸들러. */
    @RequestMapping("/greet")
    public String greet(@com.minispring.web.annotation.RequestParam String name) {
        return name + "님 안녕하세요";
    }

    /** 상태 코드를 직접 정하고 싶을 때. */
    @RequestMapping("/teapot")
    public HttpResponse teapot() {
        return HttpResponse.of(HttpStatus.BAD_REQUEST, "잘못된 요청입니다");
    }

    @RequestMapping("/boom")
    public String boom() {
        throw new IllegalStateException("의도된 폭발");
    }

    @RequestMapping("/void")
    public void nothing() {
    }

    /** 프레임워크가 모르는 파라미터 — 500이 되어야 한다. */
    @RequestMapping("/unsupported")
    public String unsupported(java.io.File file) {
        return "여기까지 오면 안 된다";
    }
}
