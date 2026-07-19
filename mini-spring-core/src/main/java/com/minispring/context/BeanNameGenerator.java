package com.minispring.context;

import com.minispring.annotation.AnnotationUtils;

/**
 * 빈 이름을 정한다. {@code @Component("...")}에 값이 있으면 그것, 없으면 클래스 이름에서 유도한다.
 *
 * <p>Phase 1에서 {@code Component.value()}를 정의만 해두고 쓰지 않았다.
 * 후보가 여럿일 때 하나를 지목하려면 타입 외의 식별자가 필요해지는데, 그것이 이름이다.
 */
public final class BeanNameGenerator {

    private BeanNameGenerator() {
    }

    public static String generate(Class<?> beanClass) {
        String declared = AnnotationUtils.findComponentValue(beanClass);
        if (!declared.isEmpty()) {
            return declared;
        }
        return decapitalize(beanClass.getSimpleName());
    }

    /**
     * 자바빈 관례의 첫 글자 소문자화. {@code MemberService → memberService}
     *
     * <p><b>단, 앞 두 글자가 모두 대문자면 그대로 둔다</b> — {@code URLParser → URLParser}.
     * 약어(URL, HTTP, ID)가 통째로 대문자로 쓰이는 관례 때문이다.
     * {@code uRLParser}로 바꿔놓으면 아무도 그 이름을 예측하지 못한다.
     *
     * <p>JDK에 같은 규칙의 {@code java.beans.Introspector.decapitalize()}가 있지만
     * 그것은 {@code java.desktop} 모듈 소속이다. 컨테이너가 데스크톱 모듈에 의존하게 만들
     * 이유가 없으므로 직접 구현한다 — 의존성을 늘리기 전에 "이게 정말 필요한 무게인가"를
     * 따져보는 연습.
     */
    private static String decapitalize(String name) {
        if (name.isEmpty()) {
            return name;
        }
        if (name.length() > 1
                && Character.isUpperCase(name.charAt(0))
                && Character.isUpperCase(name.charAt(1))) {
            return name;
        }
        return Character.toLowerCase(name.charAt(0)) + name.substring(1);
    }
}
