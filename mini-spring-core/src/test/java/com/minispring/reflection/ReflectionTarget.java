package com.minispring.reflection;

/**
 * Day 1 리플렉션 실습용 대상 클래스.
 * <p>
 * private 필드, private 생성자, private 메서드를 일부러 섞어두었다.
 * 컨테이너가 캡슐화를 어떻게 우회하는지 직접 확인하기 위한 것.
 */
public class ReflectionTarget {

    public String publicField = "public";
    private String secret = "초기값";
    private int count;

    public ReflectionTarget() {
        this("기본 생성자");
    }

    private ReflectionTarget(String secret) {
        this.secret = secret;
    }

    public String getSecret() {
        return secret;
    }

    public String greet(String name) {
        return "안녕하세요, " + name;
    }

    private int increase(int delta) {
        count += delta;
        return count;
    }
}
