# 아키텍처

> 스프린트 계획서 **4장 시스템 아키텍처**의 구성과 실제 구현을 대조한 문서.
> (Phase 4 / 7-17 "리팩터링 및 구조 다이어그램 정리" 항목)

mini-spring은 크게 **컨테이너 계층**과 **웹 계층**으로 구성된다.

---

## 1. 계획서의 4단계와 실제 구현

| 단계 | 계획서의 구성 요소 | 실제 클래스 | 동작 |
|------|-------------------|-------------|------|
| 1 | Component Scanner | `com.minispring.scanner.ComponentScanner` | 지정 패키지를 리플렉션으로 순회하여 어노테이션 부착 클래스를 탐색 |
| 2 | IoC Container | `com.minispring.context.BeanFactory` | 탐색된 클래스를 빈으로 생성하고 의존성을 주입하여 관리 |
| 3 | Handler Mapping | `com.minispring.web.HandlerMapping` | (HTTP 메서드 + 경로) → 컨트롤러 메서드의 매핑 테이블 구성 |
| 4 | DispatcherServlet | `com.minispring.web.DispatcherServlet` | HTTP 요청 수신 → 매핑 조회 → 리플렉션으로 컨트롤러 호출 → 응답 반환 |

> **이름에 대하여**: 4단계의 클래스는 계획서 표기를 따라 `DispatcherServlet`이지만
> **실제로는 서블릿이 아니다.** Servlet API 대신 JDK 내장 `HttpServer` 위에 올라간다
> (계획서 3장 기술 스택의 지정). 그래도 구조가 성립한다는 것이 이 프로젝트의 발견 중 하나다 —
> 자세한 근거는 [03-웹-계층-내부](analysis/03-웹-계층-내부.md) 7절.

---

## 2. 모듈 구조와 의존 방향

```
mini-spring/
├── mini-spring-core/          컨테이너 계층 — 아무것에도 의존하지 않는다
│   ├── annotation/            @Component @Autowired @PostConstruct @Primary
│   │                          @Qualifier @Service @Repository @LogExecutionTime
│   ├── scanner/               ComponentScanner
│   ├── aop/                   ProxyFactory, ExecutionTimeLog
│   └── context/               BeanFactory, BeanDefinition(+Registry),
│                              SingletonRegistry, ConstructorResolver,
│                              InitCallbackResolver, 예외 계층
│
├── mini-spring-web/           웹 계층 — core에 의존 (반대 방향은 불가)
│   ├── annotation/            @Controller @RequestMapping @PathVariable
│   │                          @RequestParam @ExceptionHandler @ResponseStatus
│   ├── resolver/              HandlerMethodArgumentResolver 구현들
│   └── (루트)                 DispatcherServlet, WebServer, HandlerMapping,
│                              PathPattern, TypeConverter, JsonSerializer,
│                              ExceptionHandlerRegistry
│
├── examples/                  통합 데모 앱 (계획서 6장 산출물)
│   ├── example-minispring/    mini-spring으로 만든 회원 조회 API
│   └── example-springboot/    같은 기능을 실제 Spring Boot로 (비교용)
└── benchmarks/                JMH 성능 측정
```

**의존 방향은 빌드가 강제한다.** `mini-spring-core`에 web 의존을 넣으면 Gradle이
`Circular dependency between the following tasks`로 빌드를 거부한다 — 실제로 실험해 확인했다.

---

## 3. 기동 시퀀스

```
main()
 │
 ├─ new BeanFactory("com.example.app")           ← 컨테이너 계층
 │   │
 │   ├─ [1단계] ComponentScanner.scan()
 │   │    ├─ 패키지명 → 경로 → ClassLoader.getResources()
 │   │    ├─ 디렉토리 재귀 순회로 .class 수집
 │   │    ├─ Class.forName(name, false, loader)      ← 초기화는 지연
 │   │    └─ @Component 필터 (메타 어노테이션 재귀 탐색)
 │   │
 │   ├─ [2단계] BeanDefinition 등록                   ← "누가 존재할 예정인가"
 │   │
 │   └─ [3단계] 각 정의를 인스턴스로 생성
 │        └─ getOrCreate(definition)
 │             ├─ 싱글톤 캐시에 있으면 반환             ← 재귀 종료 조건
 │             ├─ "생성 중"이면 CircularDependencyException
 │             ├─ ① ConstructorResolver로 생성자 선택
 │             │     └─ 파라미터마다 재귀 해결 (DFS)
 │             ├─ ② @PostConstruct 초기화 콜백
 │             ├─ ③ @LogExecutionTime이면 동적 프록시로 감싸기
 │             └─ ④ 싱글톤 캐시에 등록
 │
 └─ new WebServer(beanFactory, 8080).start()     ← 웹 계층
     │
     ├─ HandlerMapping        — @Controller 빈에서 (메서드+경로) 매핑 테이블 구성
     ├─ ExceptionHandlerRegistry — @ExceptionHandler 수집
     └─ HttpServer.createContext("/", …)
```

---

## 4. 요청 처리 시퀀스

```
HTTP 요청
 │
 ├─ WebServer                       ← com.sun.net.httpserver를 아는 유일한 클래스
 │    HttpExchange → HttpRequest
 │
 └─ DispatcherServlet.dispatch()    ← 프론트 컨트롤러. 모든 요청의 단일 진입점
      │
      ├─ HandlerMapping 조회 (정적 경로 > 경로 변수 패턴)
      │    └─ 실패 시: 경로 없음 → 404 / 메서드 불일치 → 405 + Allow 헤더
      │
      ├─ 인자 바인딩 — 리졸버 목록에서 첫 매칭에 위임
      │    @PathVariable → @RequestParam → HttpRequest
      │    └─ TypeConverter로 String → int/long/boolean/enum
      │
      ├─ 리플렉션 invoke
      │    └─ (AOP 프록시가 있으면 여기서 실행 시간이 측정된다)
      │
      ├─ 반환값 → 응답
      │    String이면 text/plain, 그 외 객체는 JsonSerializer로 JSON
      │
      └─ 예외 발생 시
           @ExceptionHandler(가장 가까운 상위 타입) → 내장 400 규칙 → 500
```

---

## 5. 핵심 자료구조

| 구조 | 위치 | 역할 |
|------|------|------|
| `Map<Class<?>, BeanDefinition>` | `BeanDefinitionRegistry` | "존재할 예정인 빈" — 생성 전에도 후보가 될 수 있게 한다 |
| `Map<Class<?>, Object>` | `SingletonRegistry` | 완성된 싱글톤 캐시. **이것이 곧 싱글톤 보장이고 DFS의 방문 표시** |
| `Set<Class<?>>` (LinkedHashSet) | `SingletonRegistry` | "지금 생성 중" — 순환 탐지용. 순서를 유지해야 경로를 그릴 수 있다 |
| `List<(RequestMappingInfo, HandlerMethod)>` | `HandlerMapping` | 요청 매핑 테이블. 정적 경로가 앞에 오도록 정렬 |
| `Map<Class<?>, List<Registration>>` | `ExceptionHandlerRegistry` | 컨트롤러별 예외 핸들러. 상속 거리로 가장 가까운 것을 고른다 |

> **"생성 완료"와 "생성 중"이 다른 상태**라는 것이 컨테이너 설계의 핵심이다.
> 구분하지 못하면 공유 의존성(A→C, B→C)을 순환으로 오탐한다 —
> 그래프 알고리즘의 흰색/회색/검은색 표시와 같은 구조.
