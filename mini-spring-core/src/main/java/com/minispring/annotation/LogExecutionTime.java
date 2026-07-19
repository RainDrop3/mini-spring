package com.minispring.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 메서드 실행 시간을 측정해 기록한다. 스프린트 계획서 2장 "(선택) AOP" 항목.
 *
 * <p>클래스에 붙이면 <b>모든 인터페이스 메서드</b>가, 메서드에 붙이면 <b>그 메서드만</b>
 * 측정 대상이 된다.
 *
 * <pre>
 * &#64;Service
 * &#64;LogExecutionTime
 * public class MemberService implements MemberFinder { ... }
 * </pre>
 *
 * <h2>이것이 AOP인 이유</h2>
 * 실행 시간 측정은 <b>어느 클래스에나 필요할 수 있지만 어느 클래스의 본질도 아니다.</b>
 * 이런 관심사(cross-cutting concern)를 각 메서드에 {@code long start = ...}로 흩뿌리는 대신,
 * 원본 코드를 건드리지 않고 바깥에서 덧씌우는 것이 AOP다.
 *
 * <p>mini-spring은 JDK 동적 프록시로 구현한다 — 그래서 <b>인터페이스가 있어야만</b> 동작한다.
 * 실제 Spring이 클래스 프록시를 위해 CGLIB(현재는 ByteBuddy)를 함께 쓰는 이유가 이 제약이다.
 */
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
public @interface LogExecutionTime {
}
