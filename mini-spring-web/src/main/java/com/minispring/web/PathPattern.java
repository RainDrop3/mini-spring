package com.minispring.web;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 경로 패턴. {@code /users/{id}}를 정규식으로 바꿔 실제 경로와 대조하고 변수를 뽑아낸다.
 *
 * <pre>
 *   /users/{id}        →  ^/users/([^/]+)$          변수: [id]
 *   /users/{id}/posts  →  ^/users/([^/]+)/posts$    변수: [id]
 *   /hello             →  ^/hello$                  변수: []  (정적 경로)
 * </pre>
 *
 * <p>변수 자리를 {@code ([^/]+)}로 두는 것이 핵심이다. {@code (.+)}로 하면
 * {@code /users/1/posts}가 {@code /users/{id}}에 매칭되어 {@code id="1/posts"}가 된다 —
 * 경로 변수는 <b>한 세그먼트만</b> 차지해야 한다.
 */
public final class PathPattern {

    private static final Pattern VARIABLE = Pattern.compile("\\{([^/{}]+)}");

    private final String raw;
    private final Pattern regex;
    private final List<String> variableNames;

    private PathPattern(String raw, Pattern regex, List<String> variableNames) {
        this.raw = raw;
        this.regex = regex;
        this.variableNames = variableNames;
    }

    public static PathPattern parse(String pattern) {
        if (pattern == null || pattern.isBlank()) {
            throw new IllegalArgumentException("경로 패턴은 비어 있을 수 없습니다.");
        }
        if (!pattern.startsWith("/")) {
            throw new IllegalArgumentException("경로 패턴은 '/'로 시작해야 합니다: " + pattern);
        }

        List<String> names = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        StringBuilder expression = new StringBuilder("^");

        Matcher matcher = VARIABLE.matcher(pattern);
        int cursor = 0;
        while (matcher.find()) {
            // 변수 사이의 리터럴 구간은 정규식 메타문자로 해석되면 안 되므로 quote 한다.
            expression.append(Pattern.quote(pattern.substring(cursor, matcher.start())));

            String name = matcher.group(1);
            if (!seen.add(name)) {
                throw new IllegalArgumentException(
                        "경로 변수 이름이 중복되었습니다: {" + name + "} in " + pattern);
            }
            names.add(name);
            expression.append("([^/]+)");
            cursor = matcher.end();
        }
        expression.append(Pattern.quote(pattern.substring(cursor))).append("$");

        return new PathPattern(pattern, Pattern.compile(expression.toString()),
                Collections.unmodifiableList(names));
    }

    /**
     * 경로 변수가 없는 패턴인가.
     * <p>
     * 매핑 우선순위에 쓴다 — {@code /users/me}와 {@code /users/{id}}가 둘 다 매칭될 때
     * <b>더 구체적인</b> 정적 경로가 이겨야 한다.
     */
    public boolean isStatic() {
        return variableNames.isEmpty();
    }

    /**
     * 실제 경로와 대조한다.
     *
     * @return 매칭되면 경로 변수 맵(정적 경로면 빈 맵), 아니면 비어 있는 값
     */
    public Optional<Map<String, String>> match(String path) {
        Matcher matcher = regex.matcher(path);
        if (!matcher.matches()) {
            return Optional.empty();
        }

        Map<String, String> variables = new LinkedHashMap<>();
        for (int i = 0; i < variableNames.size(); i++) {
            variables.put(variableNames.get(i), matcher.group(i + 1));
        }
        return Optional.of(Collections.unmodifiableMap(variables));
    }

    public List<String> getVariableNames() {
        return variableNames;
    }

    public String getRaw() {
        return raw;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof PathPattern that && raw.equals(that.raw);
    }

    @Override
    public int hashCode() {
        return raw.hashCode();
    }

    @Override
    public String toString() {
        return raw;
    }
}
