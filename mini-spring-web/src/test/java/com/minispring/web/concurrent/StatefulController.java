package com.minispring.web.concurrent;

import com.minispring.web.annotation.Controller;
import com.minispring.web.annotation.RequestMapping;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * <b>일부러 잘못 만든</b> 컨트롤러 — 싱글톤 빈에 가변 상태를 둔다.
 *
 * <p>Phase 1에서 "싱글톤 빈은 무상태로 설계해야 한다"를 개념으로만 적었다.
 * 웹 서버가 요청을 여러 스레드로 처리하기 시작하면 그것이 실제 위험이 된다.
 *
 * <p>경합을 <b>재현 가능하게</b> 만들기 위해 읽기와 쓰기 사이에 장벽을 둔다.
 * 모든 요청이 읽기를 마칠 때까지 아무도 쓰지 못하게 하면, 갱신 손실이 운이 아니라
 * 확정적으로 일어난다 — 테스트가 실행마다 흔들리지 않는다.
 */
@Controller
public class StatefulController {

    /** 싱글톤 빈의 가변 인스턴스 필드. 모든 요청이 이 하나를 공유한다. */
    private int count;

    private volatile CountDownLatch readBarrier = new CountDownLatch(1);
    private final Set<String> threadNames = ConcurrentHashMap.newKeySet();

    @RequestMapping("/increment")
    public String increment() {
        threadNames.add(Thread.currentThread().getName());

        int read = count;               // ① 읽고
        awaitAllReads();                //    (그 사이 다른 스레드들도 같은 값을 읽는다)
        count = read + 1;               // ② 쓴다 → 앞선 갱신이 덮여 사라진다

        return String.valueOf(count);
    }

    private void awaitAllReads() {
        readBarrier.countDown();
        try {
            readBarrier.await(2, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** 동시에 보낼 요청 수를 알려준다 — 그만큼 읽기가 끝나야 장벽이 열린다. */
    public void expectConcurrentRequests(int count) {
        this.readBarrier = new CountDownLatch(count);
    }

    public int getCount() {
        return count;
    }

    public Set<String> getThreadNames() {
        return threadNames;
    }
}
