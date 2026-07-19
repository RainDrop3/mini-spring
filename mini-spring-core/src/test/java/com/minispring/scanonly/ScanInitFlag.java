package com.minispring.scanonly;

/**
 * {@link EagerComponent}의 static 초기화 여부를 밖에서 관찰하기 위한 홀더.
 * 이 패키지는 스캔 초기화 실험 전용이라 BeanFactory 테스트가 쓰는 sample 패키지와 분리해 둔다.
 */
public class ScanInitFlag {
    public static boolean touched = false;
}
