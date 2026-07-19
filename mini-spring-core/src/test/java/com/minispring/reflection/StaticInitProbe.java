package com.minispring.reflection;

/**
 * 클래스 "로딩"과 "초기화"의 시점 차이를 관찰하기 위한 프로브.
 * static 블록은 초기화 단계에서만 실행된다.
 */
public class StaticInitProbe {
    static {
        InitFlag.probeInitialized = true;
    }
}
