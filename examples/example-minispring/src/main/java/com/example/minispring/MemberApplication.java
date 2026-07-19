package com.example.minispring;

import com.minispring.context.BeanFactory;
import com.minispring.web.WebServer;

/**
 * 예제 앱의 진입점.
 *
 * <p><b>이 클래스가 Phase 4 비교의 핵심이다.</b> Spring Boot에서는
 * {@code SpringApplication.run(...)} 한 줄이 여기 적힌 일을 전부 대신한다.
 * 무엇을 대신해주는지 알려면 손으로 써봐야 한다.
 */
public class MemberApplication {

    public static void main(String[] args) {
        long start = System.currentTimeMillis();

        // ① 컨테이너 기동 — 스캔 + 빈 생성 + 의존성 주입
        BeanFactory beanFactory = new BeanFactory("com.example.minispring");

        // ② 웹 서버 기동 — 핸들러 매핑 + 예외 핸들러 등록 + 포트 바인딩
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 8080;
        WebServer server = new WebServer(beanFactory, port);
        server.start();

        System.out.printf("mini-spring 기동 완료: 빈 %d개, 포트 %d, %dms%n",
                beanFactory.getBeanCount(), server.getPort(),
                System.currentTimeMillis() - start);

        // ③ 종료 훅 — Spring Boot는 이것도 알아서 해준다
        Runtime.getRuntime().addShutdownHook(new Thread(server::stop));
    }
}
