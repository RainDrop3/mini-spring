package com.example.bench.web;

import com.minispring.web.annotation.Controller;
import com.minispring.web.annotation.PathVariable;
import com.minispring.web.annotation.RequestMapping;
import com.minispring.web.annotation.RequestParam;

/** 디스패치 벤치마크용 컨트롤러. 핸들러 본문은 최대한 가볍게 둬서 프레임워크 비용만 남긴다. */
@Controller
public class BenchController {

    @RequestMapping("/bench/plain")
    public String plain() {
        return "ok";
    }

    @RequestMapping("/bench/items/{id}")
    public String item(@PathVariable Long id) {
        return "item";
    }

    @RequestMapping("/bench/search")
    public String search(@RequestParam String q, @RequestParam int size) {
        return "search";
    }
}
