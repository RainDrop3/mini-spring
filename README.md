# mini-spring

Spring의 내부 동작 원리를 이해하기 위해 경량 Spring 프레임워크를 **순수 JDK만으로** 직접 구현하는 학습 프로젝트.

> 제약: **본체 코드**(`mini-spring-core`, `mini-spring-web`)에는 어떤 외부 라이브러리도 쓰지 않는다
> (Spring이 내부적으로 쓰는 ASM, classgraph 포함). 의존성은 테스트용 JUnit 5뿐이다.
> Phase 4의 `examples/`·`benchmarks/`는 비교를 위한 도구이므로 이 제약의 대상이 아니다.

## 진행 현황

| Phase | 마일스톤 | 상태 |
|-------|----------|------|
| Phase 1 | **M1** — `@Component` 스캔 → 싱글톤 등록 → `getBean()` 조회 | ✅ 완료 |
| Phase 2 | **M2** — `@Autowired` 생성자 주입, 순환 의존 탐지, `@PostConstruct`, `@Primary`/`@Qualifier` | ✅ 완료 |
| Phase 3 | **M3** — `@Controller` / 디스패처 / 인자 바인딩 / `@ExceptionHandler` | ✅ 완료 |
| Phase 4 | **M4** — 실제 Spring 소스 대조 + 성능 측정 | ✅ 완료 |

## 모듈 구조

```
mini-spring/
├── mini-spring-core/          # IoC 컨테이너, 어노테이션, DI
│   └── src/main/java/com/minispring/
│       ├── annotation/        # @Component, @Autowired, @PostConstruct, @Primary,
│       │                      #   @Qualifier, @Service, @Repository, @LogExecutionTime
│       ├── scanner/           # ComponentScanner
│       ├── aop/               # ProxyFactory (동적 프록시), ExecutionTimeLog
│       └── context/           # BeanFactory, BeanDefinition(+Registry), SingletonRegistry,
│                              #   ConstructorResolver, InitCallbackResolver, 예외
├── examples/                  # 비교용 예제 앱 (Phase 4) — 제약 대상 아님
│   ├── example-minispring/
│   └── example-springboot/    # 같은 기능을 실제 Spring Boot로
├── benchmarks/                # JMH 성능 측정 (Phase 4) — 제약 대상 아님
└── mini-spring-web/           # 웹 계층 (Phase 3)
    └── src/main/java/com/minispring/web/
        ├── annotation/        # @Controller, @RequestMapping, @PathVariable,
        │                      #   @RequestParam, @ExceptionHandler, @ResponseStatus
        ├── resolver/          # HandlerMethodArgumentResolver 구현들
        └── (루트)             # DispatcherServlet, WebServer, HandlerMapping, PathPattern,
                               #   TypeConverter, JsonSerializer, ExceptionHandlerRegistry
```

모듈을 나눈 이유는 의존 방향을 빌드 도구가 강제하게 하기 위함이다 — `web → core`는 가능하지만
`core → web`은 불가능하다. 실제 Spring의 spring-core / spring-context / spring-web 분리와 같은 발상.

## 사용법

```java
// 1. 빈으로 관리할 클래스에 @Component(또는 @Service / @Repository)를 붙인다
@Repository
public class MemoryMemberRepository implements MemberRepository { ... }

@Service
public class MemberService {
    private final MemberRepository repository;

    // 생성자가 하나뿐이면 @Autowired를 생략해도 주입된다
    public MemberService(MemberRepository repository) {
        this.repository = repository;
    }
}

// 초기화 콜백 — 의존성이 모두 채워진 뒤 실행된다 ("만들기"와 "준비하기"의 분리)
@Service
public class CacheService {
    private final MemberRepository repository;
    private List<Member> cache;

    public CacheService(MemberRepository repository) { this.repository = repository; }

    @PostConstruct
    void warmUp() { cache = repository.findAll(); }
}

// 2. 패키지를 지정해 컨테이너를 띄운다 (스캔 + 빈 생성 + 의존성 연결 + 초기화 콜백이 여기서 끝난다)
BeanFactory factory = new BeanFactory("com.minispring.sample");

// 3. 타입으로 조회한다 — 몇 번을 조회해도 같은 인스턴스
MemberService service = factory.getBean(MemberService.class);
assert service == factory.getBean(MemberService.class);

// 주입된 의존성도 컨테이너가 관리하는 바로 그 싱글톤이다
assert service.getRepository() == factory.getBean(MemberRepository.class);
```

### 구현체가 여럿일 때

```java
@Component @Primary                       // 제공자가 정하는 기본값
public class FastEngine implements Engine { }

@Component
public class SlowEngine implements Engine { }

@Component
public class Racer {
    public Racer(@Qualifier("slowEngine") Engine engine) { }  // 소비자가 지목 — @Primary를 이긴다
}

factory.getBean(Engine.class);                  // → FastEngine (@Primary)
factory.getBean("slowEngine", Engine.class);    // → SlowEngine (이름으로 지목)
```

### 응답 직렬화

핸들러가 `String`을 반환하면 그대로 본문이 되고, **그 외의 객체는 JSON**이 된다.

```java
@RequestMapping("/members/{id}")
public Member findById(@PathVariable Long id) { return service.findById(id); }
// → 200, Content-Type: application/json; charset=utf-8
//   {"id":1,"name":"kim","email":"kim@example.com"}
```

record / `Collection` / `Map` / 배열 / enum / getter를 가진 객체를 지원하고, 순환 참조는 예외로 끊는다.
날짜 포맷 정책·커스텀 직렬화·역직렬화는 없다 — 그것이 필요해지는 지점이 Jackson을 쓸 지점이다.

빈 이름은 `@Component("...")`의 값이거나, 없으면 클래스 이름의 첫 글자를 소문자로 바꾼 것이다
(`MemberService` → `memberService`). 단 **앞 두 글자가 대문자면 그대로 둔다** (`URLParser` → `URLParser`).

### 부가기능 (AOP)

```java
@Service
@LogExecutionTime                  // 이 클래스 안에 측정 코드는 한 줄도 없다
public class MemberService implements MemberFinder { ... }
```

```
[mini-spring] MemberService#findById 실행 시간: 0.580 ms
```

JDK 동적 프록시로 구현했으므로 **인터페이스가 있어야 한다.** 인터페이스 없이 붙이면
기동 시점에 이유를 알려주며 실패한다 — 실제 Spring이 클래스 프록시를 위해 CGLIB을
함께 쓰는 이유가 이 제약이다.

### 조회 규칙

위에서부터 순서대로 적용된다.

| 순서 | 상황 | 결과 |
|------|------|------|
| 0 | 대입 가능한 빈이 없음 | `NoSuchBeanException` |
| 1 | 이름(`@Qualifier` / `getBean(name, type)`)이 주어짐 | 그 이름의 빈 — 없으면 `NoSuchBeanException` |
| 2 | 대입 가능한 빈이 정확히 하나 | 그 빈 |
| 3 | 정확히 일치하는 타입의 빈이 있음 | 그 빈 |
| 4 | `@Primary`가 정확히 하나 | 그 빈 (둘 이상이면 `NoUniqueBeanException`) |
| 5 | 그래도 남음 | `NoUniqueBeanException` |

> 3번이 4번보다 앞인 것은 mini-spring의 선택이다. 실제 Spring은 자동 주입 후보를 고를 때
> `@Primary`를 먼저 본다. 상속 관계인 빈이 둘 다 등록되고 하위 타입에만 `@Primary`가 붙은,
> 드문 경우에만 차이가 난다.

### 예외 계층

```
BeansException (RuntimeException)
├── NoSuchBeanException              빈이 없음
├── NoUniqueBeanException            후보가 여럿이라 특정 불가
├── NoSuitableConstructorException   생성자를 하나로 특정 불가
├── UnsatisfiedDependencyException   생성자 파라미터를 채울 수 없음 (원인 예외를 감쌈)
├── CircularDependencyException      순환 의존 (경로를 메시지에 포함)
├── BeanInitializationException      @PostConstruct 콜백 실패
└── ProxyCreationException           AOP 프록시를 만들 수 없음 (인터페이스 없음)
```

전부 런타임 예외다 — 빈 조회·생성 실패는 대개 복구 불가능한 설정 실수라
호출부에 try-catch를 강요할 이유가 없기 때문. Spring의 예외 계층도 같은 판단을 따른다.

## 웹 계층 사용법 (Phase 3)

```java
@Controller
public class HelloController {

    @RequestMapping(value = "/hello", method = HttpMethod.GET)
    public String hello(@RequestParam String name) {
        if (name.isBlank()) throw new IllegalArgumentException("이름이 필요합니다");
        return "Hello, " + name;
    }

    @RequestMapping("/users/{id}")
    public String find(@PathVariable Long id) {     // 경로 변수 + 타입 변환
        return "user:" + id;
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public String handle(IllegalArgumentException e) {
        return "오류: " + e.getMessage();
    }
}
```

```java
WebServer server = new WebServer(new BeanFactory("com.example.app"), 8080);
server.start();
```

| 요청 | 응답 |
|------|------|
| `GET /hello?name=kim` | 200 `Hello, kim` |
| `GET /hello?name=` | 400 `오류: 이름이 필요합니다` |
| `GET /hello` (파라미터 누락) | 400 |
| `GET /없는경로` | 404 |
| `POST /hello` | 405 + `Allow: GET` |

### 요청 처리 흐름

```
HTTP 요청
  │
  ├─ WebServer            ← 실제 HTTP를 아는 유일한 클래스 (JDK HttpServer 어댑터)
  │    HttpExchange → HttpRequest
  │
  └─ DispatcherServlet    ← 프론트 컨트롤러. 모든 요청의 단일 진입점
       ├─ HandlerMapping 조회 (정적 경로 > 경로 변수 패턴)
       │    └─ 없으면: 경로 자체가 없으면 404 / 메서드 불일치면 405 + Allow
       ├─ 인자 바인딩 — 리졸버 목록에서 첫 매칭에 위임
       │    @PathVariable → @RequestParam → HttpRequest
       ├─ 리플렉션 invoke
       └─ 예외 발생 시: @ExceptionHandler(가장 가까운 상위 타입) → 내장 400 규칙 → 500
```

**이름은 `DispatcherServlet`이지만 실제로는 서블릿이 아니다.** Servlet API를 쓰지 않고
JDK 내장 `com.sun.net.httpserver.HttpServer` 위에 올려 의존성 0개를 유지했다.
그래도 상관없다는 것이 이 프로젝트의 발견 중 하나다 — 요청을 받아 핸들러를 찾고 인자를 채워
호출하는 구조는 기반 기술과 무관하다. 실제로 Spring도 서블릿을 쓰지 않는 WebFlux에서는
같은 역할의 클래스를 `DispatcherHandler`라고 부른다.

## 동작 원리 (IoC 컨테이너)

```
BeanFactory("com.minispring.sample")
  │
  ├─ ComponentScanner.scan()
  │    ├─ "com.minispring.sample" → "com/minispring/sample"
  │    ├─ ClassLoader.getResources(path)  ← 복수 URL (main/test 출력 디렉토리 등)
  │    ├─ 디렉토리 재귀 순회로 .class 수집
  │    ├─ 파일 경로 → FQCN → Class.forName(name, false, loader)   ← 초기화는 지연
  │    └─ @Component 필터(메타 어노테이션 재귀 탐색) + 인스턴스화 불가 타입 제외
  │
  ├─ 1단계: BeanDefinition 등록          ← "누가 존재할 예정인가"
  │
  └─ 2단계: 각 정의를 인스턴스로 생성
       └─ getOrCreate(definition)
            ├─ 싱글톤 캐시에 있으면 반환                  ← 재귀 종료 조건 = 싱글톤 보장
            ├─ 이미 "생성 중"이면 CircularDependencyException
            └─ ConstructorResolver로 생성자 선택
                 └─ 파라미터마다 resolveDefinition() → getOrCreate()   ← 재귀(DFS)
```

핵심은 **"생성 완료"(싱글톤 캐시)와 "생성 중"(추적 Set)이 다른 상태**라는 것이다.
구분하지 못하면 공유 의존성(A→C, B→C)을 순환으로 오탐한다 — 그래프 DFS의 검은색/회색 표시와 같은 구조.

## 알려진 범위 제한 (의도적)

- **JAR 내부 스캔 미지원.** 파일시스템 디렉토리만 훑는다. 원리는 동일하고 `JarFile` 순회로 바뀔 뿐이다.
- **`Class.forName`으로 후보 클래스를 전부 로드한다.** 실제 Spring은 ASM으로 바이트코드 메타데이터만
  읽어 불필요한 클래스 로딩을 피한다. 여기서는 `initialize=false`로 static 초기화만 지연시키는 선에서 타협했다.
- **생성자 주입만 지원.** 필드·setter 주입은 없다. 그래서 순환 의존은 **탐지 후 예외**로 끝난다 —
  Spring이 필드 주입에서 순환을 푸는 3단계 캐시(`singletonFactories`)는 구현하지 않았다.
  생성자 주입은 원리적으로 순환을 풀 수 없다(생성자가 끝나야 객체가 존재하는데 서로의 완성을 기다린다).
- **`@AliasFor` 없음.** 메타 어노테이션의 이름은 `value()`라는 String 속성이라는 관례에 기댄다.
- **스코프·라이프사이클 콜백 없음.** 모든 빈은 싱글톤이고 `@PostConstruct` 같은 훅은 없다.

웹 계층(Phase 3):

- **JSON은 "간단 JSON"까지.** 직렬화만 있고 역직렬화·콘텐츠 협상·커스텀 컨버터는 없다.
- **뷰 리졸버 / 템플릿 엔진 없음.**
- **클래스 레벨 `@RequestMapping` 없음.** 메서드 단위 매핑만 — 경로 조합 규칙은 범위 밖.
- **`@ControllerAdvice` 없음.** `@ExceptionHandler`는 자기 컨트롤러 안에서만 적용된다.
- **필터/인터셉터, 정적 리소스, 파일 업로드, HTTPS 없음.**
- **어노테이션 없는 파라미터는 바인딩하지 않는다.** Spring은 단순 타입을 암묵적으로
  `@RequestParam`으로 취급하지만, 여기서는 규칙을 명시적으로 유지했다.

### Spring과 일부러 다르게 둔 곳

| 지점 | mini-spring | 실제 Spring |
|------|-------------|-------------|
| 타입 조회 tie-break | 정확 일치 타입이 `@Primary`보다 우선 | 자동 주입 시 `@Primary`를 먼저 봄 |
| `@ExceptionHandler` 기본 상태 | 500 (상태를 안 정했다는 사실을 드러냄) | 200 |
| `boolean` 변환 | `true`/`false`만 허용, 그 외 400 | `Boolean.parseBoolean` (오타는 `false`) |

다르다는 것을 **알고** 다르게 둔 것과 모르고 다른 것은 다르다. 각 판단의 이유는
[학습 로그](docs/learning-log.md)에 적어두었다.

## 빌드 / 테스트

```powershell
.\gradlew.bat test     # 전체 테스트
.\gradlew.bat build
```

Gradle Wrapper를 포함하므로 Gradle 전역 설치는 필요 없다. JDK 21 필요.

## 문서

### 분석 (Phase 4)

실제 Spring Framework `v6.2.1` 소스와의 대조. 모든 인용에 파일·줄번호가 붙어 있다.

- **[00 — 종합: Spring은 왜 그렇게 생겼는가](docs/analysis/00-종합.md)** ← 먼저 읽어도 되는 결론
- [01 — 동일 예제 앱 비교](docs/analysis/01-예제-앱-비교.md) — mini-spring vs Spring Boot
- [02 — IoC/DI 내부 대조](docs/analysis/02-IoC-DI-내부.md) — ASM 스캔, 3단계 캐시
- [03 — 웹 계층 내부 대조](docs/analysis/03-웹-계층-내부.md) — `doDispatch` 1:1 대응표
- [04 — 성능 측정](docs/analysis/04-성능-측정.md) — JMH

몇 가지 결과:

| 측정 | 결과 |
|---|---|
| 리플렉션 호출 (캐싱됨) | 6.1 ns — 직접 호출의 11배, DB 조회의 1/100,000 |
| 리플렉션 (매번 탐색) | 28.1 ns — **캐싱한 것의 4배**. 비용의 대부분은 탐색이다 |
| 컨테이너 기동 (빈 500개) | 12.1 ms — 그중 **95%가 스캔**, 빈 생성은 0.15ms |
| 요청 디스패치 (정적 경로) | 83 ns |
| 예제 앱 기동 | mini-spring 215ms vs Spring Boot 2,484ms |

### 계획서

- [아키텍처](docs/ARCHITECTURE.md) — 계획서 4장 시스템 아키텍처와 실제 구현 대조
- [Phase 1 구현 계획](docs/PHASE1_구현계획.md)
- [Phase 2 구현 계획](docs/PHASE2_구현계획.md)
- [Phase 3 구현 계획](docs/PHASE3_구현계획.md)
- [Phase 4 구현 계획](docs/PHASE4_구현계획.md)
- [학습 로그](docs/learning-log.md)
