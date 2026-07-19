package com.minispring.stereotype;

import com.minispring.annotation.Service;

/** @Service로 표시하고 이름까지 지정한 빈 — 메타 어노테이션의 value()가 읽혀야 한다. */
@Service("주문서비스")
public class OrderService {

    private final OrderRepository repository;

    public OrderService(OrderRepository repository) {
        this.repository = repository;
    }

    public OrderRepository getRepository() {
        return repository;
    }
}
