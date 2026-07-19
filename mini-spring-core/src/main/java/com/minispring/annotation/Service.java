package com.minispring.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 비즈니스 로직을 담당하는 빈임을 표시한다.
 *
 * <p><b>기능은 하나도 없다.</b> {@link Component}를 달고 있을 뿐이고, 스캐너가
 * 재귀 탐색으로 그것을 발견한다({@link AnnotationUtils}). {@code @Component}와
 * 동작이 완전히 같으면서도 존재하는 이유는 <b>읽는 사람에게 계층을 알려주기 위해서</b>다.
 *
 * <p>실제 Spring에서는 여기에 더해 AOP 포인트컷의 대상을 지정하는 기준으로도 쓰인다
 * ({@code @Repository}는 예외 변환까지 받는다). 같은 마커라도 <b>읽는 쪽이 늘어나면
 * 의미가 늘어난다</b>는 것을 보여주는 예.
 */
@Component
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface Service {
    String value() default "";
}
