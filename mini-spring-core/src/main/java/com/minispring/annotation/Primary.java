package com.minispring.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 같은 타입의 후보가 여럿일 때 <b>기본으로 선택될</b> 빈임을 표시한다.
 *
 * <p>{@link Qualifier}와의 차이가 핵심이다.
 * {@code @Primary}는 <b>제공자</b>가 정하는 기본값이라 선언 지점 한 곳에만 붙고,
 * {@code @Qualifier}는 <b>소비자</b>가 지목하는 선택이라 사용 지점마다 붙는다.
 * 그래서 {@code @Qualifier}가 {@code @Primary}를 이긴다 — 더 구체적인 의사표시이기 때문.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface Primary {
}
