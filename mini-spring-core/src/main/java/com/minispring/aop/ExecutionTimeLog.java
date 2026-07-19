package com.minispring.aop;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 측정된 실행 시간이 모이는 곳.
 *
 * <p>기본 동작은 표준 출력에 찍는 것이고, 최근 기록은 메모리에도 남겨 테스트가 확인할 수 있게 한다.
 *
 * <p><b>솔직한 한계</b>: 정적 상태라 테스트끼리 간섭할 수 있고(그래서 {@link #clear()}가 있다),
 * 실제 프레임워크라면 로깅 추상화를 거치거나 측정 결과를 수집기에 넘겨야 한다.
 * 학습 목적에서 "프록시가 실제로 끼어들었다"를 눈으로 확인하는 것이 목적이므로 이 정도로 둔다.
 */
public final class ExecutionTimeLog {

    private static final List<Entry> ENTRIES = new CopyOnWriteArrayList<>();

    private static volatile boolean printEnabled = true;

    private ExecutionTimeLog() {
    }

    static void record(String signature, long nanos) {
        ENTRIES.add(new Entry(signature, nanos));
        if (printEnabled) {
            System.out.printf("[mini-spring] %s 실행 시간: %.3f ms%n", signature, nanos / 1_000_000.0);
        }
    }

    /** 기록된 측정값 (오래된 것부터). */
    public static List<Entry> entries() {
        return Collections.unmodifiableList(new ArrayList<>(ENTRIES));
    }

    public static void clear() {
        ENTRIES.clear();
    }

    /** 테스트에서 콘솔 출력을 끄고 싶을 때. */
    public static void setPrintEnabled(boolean enabled) {
        printEnabled = enabled;
    }

    /**
     * @param signature 측정 대상 (예: {@code MemberService#findById})
     * @param nanos     걸린 시간(나노초)
     */
    public record Entry(String signature, long nanos) {
    }
}
