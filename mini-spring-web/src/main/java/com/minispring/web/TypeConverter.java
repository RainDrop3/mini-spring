package com.minispring.web;

import java.util.Locale;

/**
 * 문자열을 파라미터 타입으로 바꾼다.
 *
 * <p><b>HTTP는 전부 문자열이고 자바 메서드는 타입이 있다.</b> 그 사이를 잇는 층이
 * 반드시 필요하다. 이 클래스가 하는 일은 {@code if-else} 몇 줄이지만,
 * 실제 Spring이 {@code ConversionService}라는 큰 추상화를 두는 이유를 가늠할 수 있다 —
 * 커스텀 타입, 날짜 포맷, 컬렉션, 사용자 정의 컨버터 등록까지 감당해야 하기 때문.
 */
public final class TypeConverter {

    private TypeConverter() {
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static Object convert(String value, Class<?> targetType, String parameterName) {
        if (targetType == String.class) {
            return value;
        }

        try {
            if (targetType == int.class || targetType == Integer.class) {
                return Integer.valueOf(value.trim());
            }
            if (targetType == long.class || targetType == Long.class) {
                return Long.valueOf(value.trim());
            }
            if (targetType == double.class || targetType == Double.class) {
                return Double.valueOf(value.trim());
            }
            if (targetType == boolean.class || targetType == Boolean.class) {
                return parseBoolean(value, parameterName);
            }
            if (targetType.isEnum()) {
                return Enum.valueOf((Class<Enum>) targetType, value.trim().toUpperCase(Locale.ROOT));
            }
        } catch (IllegalArgumentException e) {
            throw new TypeMismatchException(parameterName, value, targetType);
        }

        throw new TypeMismatchException(parameterName, value, targetType);
    }

    /**
     * {@code Boolean.parseBoolean}은 "abc"를 조용히 {@code false}로 만든다.
     * 프레임워크가 그러면 오타가 기본값처럼 동작해버리므로, 모르는 값은 거절한다.
     */
    private static Boolean parseBoolean(String value, String parameterName) {
        String normalized = value.trim().toLowerCase(Locale.ROOT);
        if ("true".equals(normalized)) {
            return Boolean.TRUE;
        }
        if ("false".equals(normalized)) {
            return Boolean.FALSE;
        }
        throw new TypeMismatchException(parameterName, value, Boolean.class);
    }
}
