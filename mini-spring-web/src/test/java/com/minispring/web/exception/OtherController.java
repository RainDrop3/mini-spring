package com.minispring.web.exception;

import com.minispring.web.annotation.Controller;
import com.minispring.web.annotation.RequestMapping;

/**
 * 예외 핸들러가 <b>없는</b> 컨트롤러.
 * OrderController의 핸들러가 여기까지 적용되지 않는다는 것을 확인하기 위한 것.
 */
@Controller
public class OtherController {

    @RequestMapping("/other/fail")
    public String fail() {
        throw new IllegalArgumentException("여기엔 핸들러가 없다");
    }
}
