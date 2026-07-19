package com.minispring.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 의존성 주입이 끝난 뒤 호출될 초기화 콜백을 표시한다.
 *
 * <pre>
 * &#64;Service
 * public class CacheService {
 *     private final Repository repository;
 *     private Map&lt;Long, Member&gt; cache;
 *
 *     public CacheService(Repository repository) { this.repository = repository; }
 *
 *     &#64;PostConstruct
 *     void warmUp() { cache = repository.loadAll(); }   // 생성자에서는 할 수 없는 일
 * }
 * </pre>
 *
 * <p><b>왜 생성자가 아니라 별도 콜백인가</b>: 생성자는 "객체를 만드는" 자리다.
 * 무거운 초기화(캐시 예열, 커넥션 검증)를 생성자에 넣으면 객체 생성과 부수효과가 뒤섞이고,
 * 테스트에서 {@code new}로 만들기만 해도 그 일이 벌어진다.
 * 초기화 시점을 분리하면 <b>"만들기"와 "준비하기"를 나눌 수</b> 있다.
 *
 * <p>규칙: 파라미터가 없어야 하고, 한 클래스에 하나만 붙일 수 있다.
 * 상속 관계에서는 <b>부모의 콜백이 먼저</b> 실행된다.
 *
 * <p>실제 Spring은 JSR-250의 {@code jakarta.annotation.PostConstruct}를 쓰고
 * {@code CommonAnnotationBeanPostProcessor}가 처리한다. 우리는 외부 의존성을 두지 않으므로
 * 같은 이름의 어노테이션을 직접 정의한다.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface PostConstruct {
}
