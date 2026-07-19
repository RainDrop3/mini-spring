package com.minispring.web;

import java.lang.reflect.Array;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.RecordComponent;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 객체를 JSON 문자열로 바꾼다. 스프린트 계획서의 "응답 직렬화(문자열/간단 JSON)" 항목.
 *
 * <h2>지원하는 것</h2>
 * {@code null} / 문자열 / 숫자 / 불리언 / enum / 배열 / {@link Collection} / {@link Map} /
 * <b>record</b> / getter를 가진 평범한 객체.
 *
 * <h2>일부러 하지 않는 것</h2>
 * 날짜 포맷 정책, 커스텀 직렬화 등록, 필드 이름 전략, 역직렬화.
 * 이것들이 필요해지는 순간이 <b>Jackson 같은 라이브러리를 쓰기 시작할 지점</b>이고,
 * 실제 Spring이 {@code HttpMessageConverter}라는 층을 따로 둔 이유이기도 하다.
 *
 * <h2>순환 참조</h2>
 * A가 B를, B가 A를 참조하면 직렬화는 무한히 깊어진다. 방문 중인 객체를 추적해 끊는다 —
 * Phase 2의 빈 의존성 순환, Phase 2 Day 8의 어노테이션 메타 순환에 이어
 * <b>같은 패턴이 세 번째로</b> 나온 자리다.
 */
public final class JsonSerializer {

    private JsonSerializer() {
    }

    public static String toJson(Object value) {
        StringBuilder out = new StringBuilder();
        // IdentityHashMap 기반인 이유: equals()가 아니라 '같은 객체인가'로 판정해야 한다.
        // 값이 같은 별개의 객체(예: 동일한 record 둘)를 순환으로 오탐하면 안 되기 때문.
        write(value, out, Collections.newSetFromMap(new IdentityHashMap<>()));
        return out.toString();
    }

    private static void write(Object value, StringBuilder out, Set<Object> visiting) {
        if (value == null) {
            out.append("null");
            return;
        }
        if (value instanceof String || value instanceof Character) {
            writeString(value.toString(), out);
            return;
        }
        if (value instanceof Boolean) {
            out.append(value);
            return;
        }
        if (value instanceof Number number) {
            writeNumber(number, out);
            return;
        }
        if (value instanceof Enum<?> enumValue) {
            writeString(enumValue.name(), out);
            return;
        }

        // 여기서부터는 중첩될 수 있는 타입 — 순환을 막는다.
        if (!visiting.add(value)) {
            throw new JsonSerializationException(
                    "순환 참조가 있어 JSON으로 바꿀 수 없습니다: " + value.getClass().getName());
        }
        try {
            if (value instanceof Collection<?> collection) {
                writeArray(collection, out, visiting);
            } else if (value.getClass().isArray()) {
                writeArray(toList(value), out, visiting);
            } else if (value instanceof Map<?, ?> map) {
                writeMap(map, out, visiting);
            } else if (value.getClass().isRecord()) {
                writeRecord(value, out, visiting);
            } else {
                writeBean(value, out, visiting);
            }
        } finally {
            // 형제 노드가 같은 객체를 다시 참조하는 것은 순환이 아니다.
            // 빠져나올 때 지워야 A{x, x} 같은 정상 구조를 오탐하지 않는다.
            visiting.remove(value);
        }
    }

    private static void writeArray(Iterable<?> values, StringBuilder out, Set<Object> visiting) {
        out.append('[');
        boolean first = true;
        for (Object element : values) {
            if (!first) {
                out.append(',');
            }
            write(element, out, visiting);
            first = false;
        }
        out.append(']');
    }

    private static void writeMap(Map<?, ?> map, StringBuilder out, Set<Object> visiting) {
        out.append('{');
        boolean first = true;
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            if (!first) {
                out.append(',');
            }
            // JSON의 키는 반드시 문자열이다.
            writeString(String.valueOf(entry.getKey()), out);
            out.append(':');
            write(entry.getValue(), out, visiting);
            first = false;
        }
        out.append('}');
    }

    /** record는 컴포넌트 순서가 선언 순서로 보장된다 — 출력이 안정적이라는 뜻. */
    private static void writeRecord(Object value, StringBuilder out, Set<Object> visiting) {
        out.append('{');
        RecordComponent[] components = value.getClass().getRecordComponents();
        for (int i = 0; i < components.length; i++) {
            if (i > 0) {
                out.append(',');
            }
            writeString(components[i].getName(), out);
            out.append(':');
            write(readValue(value, components[i].getAccessor()), out, visiting);
        }
        out.append('}');
    }

    /**
     * getXxx()/isXxx() 규약을 따르는 평범한 객체.
     * <p>
     * <b>프로퍼티 이름으로 정렬</b>한다. {@code getMethods()}의 순서는 JVM이 보장하지 않으므로
     * 정렬이 필요한데, 메서드 이름으로 정렬하면 {@code getName}과 {@code isActive}가
     * 접두사 때문에 뒤섞여 결과를 예측할 수 없다. 사용자가 보는 것은 프로퍼티 이름이다.
     * <p>
     * (record는 선언 순서가 보장되므로 정렬하지 않는다 — 그쪽이 더 자연스러운 출력이다.)
     */
    private static void writeBean(Object value, StringBuilder out, Set<Object> visiting) {
        Map<String, Method> properties = new java.util.TreeMap<>();
        for (Method method : value.getClass().getMethods()) {
            String propertyName = propertyNameOf(method);
            if (propertyName != null) {
                properties.put(propertyName, method);
            }
        }

        out.append('{');
        boolean first = true;
        for (Map.Entry<String, Method> property : properties.entrySet()) {
            if (!first) {
                out.append(',');
            }
            writeString(property.getKey(), out);
            out.append(':');
            write(readValue(value, property.getValue()), out, visiting);
            first = false;
        }
        out.append('}');
    }

    /** getter가 아니면 null. {@code getClass()}는 제외한다. */
    private static String propertyNameOf(Method method) {
        if (method.getParameterCount() != 0 || Modifier.isStatic(method.getModifiers())
                || method.getDeclaringClass() == Object.class) {
            return null;
        }

        String name = method.getName();
        if (name.startsWith("get") && name.length() > 3) {
            return decapitalize(name.substring(3));
        }
        if (name.startsWith("is") && name.length() > 2
                && (method.getReturnType() == boolean.class
                || method.getReturnType() == Boolean.class)) {
            return decapitalize(name.substring(2));
        }
        return null;
    }

    private static String decapitalize(String name) {
        if (name.length() > 1 && Character.isUpperCase(name.charAt(1))) {
            return name;
        }
        return Character.toLowerCase(name.charAt(0)) + name.substring(1);
    }

    private static Object readValue(Object target, Method accessor) {
        try {
            accessor.setAccessible(true);
            return accessor.invoke(target);
        } catch (InvocationTargetException e) {
            throw new JsonSerializationException(
                    accessor.getName() + " 호출이 실패했습니다", e.getCause());
        } catch (ReflectiveOperationException e) {
            throw new JsonSerializationException(accessor.getName() + " 값을 읽을 수 없습니다", e);
        }
    }

    private static Iterable<Object> toList(Object array) {
        int length = Array.getLength(array);
        java.util.List<Object> elements = new java.util.ArrayList<>(length);
        for (int i = 0; i < length; i++) {
            elements.add(Array.get(array, i));
        }
        return elements;
    }

    /**
     * JSON에는 NaN·Infinity가 없다. 그대로 쓰면 문법에 맞지 않는 문서가 나오므로
     * {@code null}로 바꾼다 — 대부분의 JSON 라이브러리와 같은 선택.
     */
    private static void writeNumber(Number number, StringBuilder out) {
        double doubleValue = number.doubleValue();
        if (Double.isNaN(doubleValue) || Double.isInfinite(doubleValue)) {
            out.append("null");
        } else {
            out.append(number);
        }
    }

    /**
     * 문자열 이스케이프. <b>여기를 빠뜨리면 값에 따옴표 하나만 들어가도 JSON이 깨진다</b> —
     * 그리고 사용자 입력이 그대로 들어오면 응답 구조를 바꿔치기당할 수 있다.
     */
    private static void writeString(String value, StringBuilder out) {
        out.append('"');
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                case '\b' -> out.append("\\b");
                case '\f' -> out.append("\\f");
                default -> {
                    if (c < 0x20) {
                        out.append(String.format(Locale.ROOT, "\\u%04x", (int) c));
                    } else {
                        // 한글 등 그 밖의 문자는 UTF-8로 그대로 내보낸다.
                        // 유니코드 이스케이프로 바꿀 필요가 없다 — 응답에 charset을 명시하므로.
                        //
                        // (주의: 이 주석에 백슬래시+u+네자리를 그대로 쓰면 컴파일 에러가 난다.
                        //  자바 컴파일러는 파싱 전에 소스 전체에서 유니코드 이스케이프를 치환하는데,
                        //  그 단계는 주석인지 코드인지 구분하지 않기 때문이다.)
                        out.append(c);
                    }
                }
            }
        }
        out.append('"');
    }
}
