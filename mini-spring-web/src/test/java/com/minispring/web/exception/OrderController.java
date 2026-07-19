package com.minispring.web.exception;

import com.minispring.web.HttpRequest;
import com.minispring.web.HttpStatus;
import com.minispring.web.annotation.Controller;
import com.minispring.web.annotation.ExceptionHandler;
import com.minispring.web.annotation.PathVariable;
import com.minispring.web.annotation.RequestMapping;
import com.minispring.web.annotation.RequestParam;
import com.minispring.web.annotation.ResponseStatus;

/** Day 12 예외 처리 테스트용 컨트롤러. */
@Controller
public class OrderController {

    @RequestMapping("/orders/{id}")
    public String find(@PathVariable Long id) {
        if (id <= 0) {
            throw new IllegalArgumentException("주문 번호는 양수여야 합니다: " + id);
        }
        if (id > 1000) {
            throw new OrderNotFoundException(id);
        }
        return "order:" + id;
    }

    @RequestMapping("/orders")
    public String create(@RequestParam String item) {
        return "created:" + item;
    }

    /** 어떤 핸들러도 잡지 않는 예외. */
    @RequestMapping("/explode")
    public String explode() {
        throw new IllegalStateException("아무도 못 잡는다");
    }

    // --- 예외 핸들러 ---

    /** 가장 구체적인 타입 — IllegalArgumentException이 나면 이쪽이 이겨야 한다. */
    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public String handleIllegalArgument(IllegalArgumentException e) {
        return "잘못된 입력: " + e.getMessage();
    }

    /** 상위 타입 — IllegalStateException처럼 더 가까운 핸들러가 없을 때만 걸린다. */
    @ExceptionHandler(RuntimeException.class)
    public String handleRuntime(RuntimeException e) {
        return "런타임 오류: " + e.getMessage();
    }

    /** 예외와 요청을 함께 받는 핸들러. */
    @ExceptionHandler(OrderNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public String handleNotFound(OrderNotFoundException e, HttpRequest request) {
        return "없는 주문(" + e.getOrderId() + ") 요청 경로=" + request.getPath();
    }

    /** 바인딩 단계에서 나는 400도 가로챌 수 있다. */
    @ExceptionHandler(com.minispring.web.MissingParameterException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public String handleMissingParam(com.minispring.web.MissingParameterException e) {
        return "파라미터를 확인하세요: " + e.getMessage();
    }
}
