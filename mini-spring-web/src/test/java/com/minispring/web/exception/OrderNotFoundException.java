package com.minispring.web.exception;

public class OrderNotFoundException extends RuntimeException {

    private final long orderId;

    public OrderNotFoundException(long orderId) {
        super("주문을 찾을 수 없습니다: " + orderId);
        this.orderId = orderId;
    }

    public long getOrderId() {
        return orderId;
    }
}
