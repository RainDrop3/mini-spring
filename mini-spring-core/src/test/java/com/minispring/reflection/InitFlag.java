package com.minispring.reflection;

/**
 * {@link StaticInitProbe}의 초기화 여부를 밖에서 관찰하기 위한 별도 홀더.
 * <p>
 * 프로브 클래스 자신의 static 필드를 읽으면 그 순간 초기화가 트리거되어 관찰이 불가능하다.
 * 그래서 플래그를 다른 클래스에 둔다.
 */
public class InitFlag {
    public static boolean probeInitialized = false;
}
