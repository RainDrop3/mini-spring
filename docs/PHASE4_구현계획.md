# Phase 4 구현 계획 — 실제 Spring과의 비교 분석

> **프로젝트**: mini-spring (경량 Spring 프레임워크 직접 구현)
> **Phase 4 목표(M4)**: 직접 만든 것과 실제 Spring을 **소스 수준에서 대조**해,
> "왜 Spring은 그렇게 생겼는가"를 자기 언어로 설명할 수 있게 된다
> **주 목적**: 지금까지가 "만들어보며 이해하기"였다면, 여기서는 **만든 것을 기준 삼아 진짜를 읽는다.**

---

## 0. 출발점

M1~M3까지 만든 것은 이렇다.

```java
// IoC + DI (M1, M2)
BeanFactory factory = new BeanFactory("com.example.app");
MemberService service = factory.getBean(MemberService.class);

// 웹 (M3)
new WebServer(factory, 8080).start();   // GET /users/42 → 컨트롤러 빈의 메서드 실행
```

테스트 150개, 외부 의존성 0개, 순수 JDK. **이제 이 코드가 "읽기 위한 렌즈"가 된다.**
Spring의 `DefaultListableBeanFactory`를 아무 준비 없이 열면 6천 줄의 벽이지만,
"내가 만든 `BeanFactory`의 그 자리는 어디인가"를 들고 가면 길이 보인다.

### 0.1 확정 범위

| 항목 | 결정 |
|------|------|
| 산출물 | `docs/analysis/` 아래 **주제별 문서 4개 + 종합 1개** |
| 소스 대조 | **실제 Spring 핵심 클래스를 직접 읽고** 우리 코드와 대응시킨다 |
| 코드 작업 | ① mini-spring / Spring Boot **동일 예제 앱** ② **성능 측정** |
| 일정 | Day 13~16 (Phase 1~3과 같은 리듬, 하루 한 주제·한 커밋) |

### 0.2 의존성 제약의 경계를 다시 긋는다

지금까지 이 프로젝트의 제약은 **"본체 코드는 순수 JDK만"**이었다.
Phase 4에는 Spring Boot 예제와 벤치마크가 들어오므로 그 경계를 명시해야 한다.

```
mini-spring/
├── mini-spring-core/        ← 본체. 제약 유지 (JDK only, 테스트만 JUnit)
├── mini-spring-web/         ← 본체. 제약 유지
├── examples/
│   ├── example-minispring/  ← mini-spring으로 만든 예제 앱
│   └── example-springboot/  ← 같은 기능을 Spring Boot로 (Spring 의존성 O)
└── benchmarks/              ← 성능 측정 (JMH 의존성 O)
```

> **핵심**: 제약은 **본체 두 모듈에만** 적용된다. 예제와 벤치마크는 비교를 위한 도구이지
> 프레임워크의 일부가 아니다. 루트 `build.gradle.kts`의 제약 주석도 이에 맞게 고친다.
> — "제약을 어디까지 적용할 것인가"를 정하는 것 자체가 설계 판단이다.

> **범위 제한**
> - Spring의 **모든** 기능을 다루지 않는다. 우리가 만든 것과 대응되는 부분 + 우리가 일부러
>   생략한 부분에 집중한다.
> - AOP, 트랜잭션, 데이터 액세스는 우리가 만들지 않았으므로 "왜 이 프로젝트 범위 밖이었는가"
>   정도만 언급한다.
> - Spring Boot의 자동 설정(auto-configuration)은 예제 앱에서 **결과만** 관찰하고
>   내부 메커니즘까지 파고들지 않는다.

---

## 1. Day 13 — 동일 예제 앱 대조

**추상적인 비교 대신 같은 기능을 두 번 만들어 나란히 놓는 것**부터 시작한다.

### 작업 내용

- [ ] `examples/example-minispring` 모듈 — mini-spring으로 회원 조회 API
  ```
  GET /members/{id}        → 회원 조회
  GET /members?name=kim    → 이름으로 검색
  POST 대신 GET만 (JSON이 없으므로 문자열 응답)
  ```
  구성: `MemberRepository`(인터페이스) + `MemoryMemberRepository`(`@Repository`)
  + `MemberService`(`@Service`) + `MemberController`(`@Controller`) + `main()`
- [ ] `examples/example-springboot` 모듈 — **똑같은 기능**을 Spring Boot로
  - 어노테이션 이름이 대부분 그대로라는 것을 눈으로 확인 (`@Service`, `@Repository`,
    `@RestController`, `@GetMapping`, `@PathVariable`, `@RequestParam`)
  - 다른 것: `@RestController`(= `@Controller` + `@ResponseBody`), JSON 자동 직렬화,
    `@SpringBootApplication`, 내장 톰캣
- [ ] 두 앱을 **실제로 띄워** 같은 요청에 같은 결과가 나오는지 확인하고 응답을 문서에 기록
- [ ] 산출물: **`docs/analysis/01-예제-앱-비교.md`**
  - 소스 나란히 비교(같은 부분 / 다른 부분)
  - 우리 코드에서 `main()`이 하는 일을 Spring Boot는 누가 대신 해주는가
  - 의존성 개수·기동 시간·JAR 크기 비교 (숫자로)

### 학습해야 할 개념·원리

| 개념 | 왜 배우는가 |
|------|-------------|
| **어노테이션 이름이 같다는 것의 의미** | `@Service`, `@PathVariable`을 우리가 직접 만들었고 Spring 것과 이름·시그니처가 거의 같다. 우연이 아니라 **의도적으로 맞춘 것**이고, 그래서 "Spring을 안다"는 감각이 어디서 오는지 알 수 있다 — 어노테이션은 결국 마커일 뿐이고 진짜는 그것을 읽는 쪽이라는 Day 2의 결론이 여기서 완결된다. |
| **`main()`이 사라진 자리** | 우리는 `new BeanFactory(...)`, `new WebServer(...).start()`를 손으로 쓴다. Spring Boot는 `SpringApplication.run()` 한 줄이다. 그 한 줄이 무엇을 대신하는지 목록으로 적어보면 자동 설정의 정체가 드러난다. |
| **의존성의 무게** | 우리는 0개, Spring Boot는 수십 개. 얻는 것과 치르는 값을 숫자로 비교한다. "가볍다"·"무겁다"를 감이 아니라 근거로 말하는 연습. |
| **`@RestController`의 정체** | `@Controller` + `@ResponseBody`의 합성. Day 8의 메타 어노테이션이 실무에서 어떻게 쓰이는지 보여주는 가장 흔한 예. |

### 완료 기준
두 앱이 같은 요청에 (JSON 포맷 차이를 제외하고) 같은 결과를 돌려주고,
`01-예제-앱-비교.md`에 소스 대조표와 숫자 비교가 담긴다.

---

## 2. Day 14 — IoC/DI 내부 대조 (Spring 소스 읽기)

### 준비: Spring 소스 확보

- [ ] 특정 태그로 **얕은 클론** (버전을 고정해야 인용한 줄 번호가 재현된다)
  ```bash
  git clone --depth 1 --branch v6.2.1 https://github.com/spring-projects/spring-framework .spring-source
  ```
  > 계획 단계에서는 `v6.2.0`으로 적었으나, Day 13의 예제 앱(Spring Boot 3.4.1)이 실제로
  > 끌어오는 버전이 **6.2.1**이었다. 읽는 소스와 돌려본 코드가 어긋나면 대조의 의미가 없으므로
  > 실측한 버전에 맞췄다.
- [ ] `.gitignore`에 `.spring-source/` 추가 — 저장소에 남기지 않는다
- [ ] 문서에 인용할 때는 **버전 태그 + 파일 경로 + 메서드명**을 함께 적어 검증 가능하게

### 읽을 클래스와 대조할 우리 코드

| Spring | mini-spring | 볼 것 |
|--------|-------------|-------|
| `ClassPathBeanDefinitionScanner` | `ComponentScanner` | 스캔 대상 선별, 필터 |
| `SimpleMetadataReader` (ASM) | `Class.forName(name, false, loader)` | **바이트코드만 읽기 vs 클래스 로딩** |
| `BeanDefinition` / `RootBeanDefinition` | `BeanDefinition` | 우리가 담지 않은 것들(스코프, 지연, 팩토리 메서드) |
| `DefaultListableBeanFactory#doResolveDependency` | `BeanFactory#resolveDefinition` | 후보 해소 순서, `@Primary`/`@Qualifier` |
| `AbstractAutowireCapableBeanFactory#createBean` | `BeanFactory#createBean` | 생성 단계가 몇 개로 쪼개져 있는지 |
| `ConstructorResolver#autowireConstructor` | `ConstructorResolver` | 생성자 선택 규칙 |
| `DefaultSingletonBeanRegistry` | `SingletonRegistry` | **3단계 캐시의 실물** |

- [ ] **Day 7에서 개념으로만 다룬 3단계 캐시를 실제 코드로 확인한다**
  - `singletonObjects` / `earlySingletonObjects` / `singletonFactories`
  - `getSingleton(String, boolean allowEarlyReference)`가 어떻게 미완성 참조를 넘기는지
  - `singletonsCurrentlyInCreation` — 우리 `inCreation`과 같은 자리
- [ ] 우리가 **없어서 못 하는 것** 목록화: `BeanPostProcessor`, 스코프, 지연 초기화,
      `FactoryBean`, 이벤트, 환경/프로퍼티
- [ ] 산출물: **`docs/analysis/02-IoC-DI-내부.md`**

### 학습해야 할 개념·원리

| 개념 | 왜 배우는가 |
|------|-------------|
| **ASM으로 메타데이터만 읽는 이유** | Phase 1에서 "우리는 `Class.forName`으로 타협한다"고 적어두고 넘어간 지점. 실제 코드를 보면 후보가 아닌 클래스를 JVM에 로드하지 않으려는 것이 얼마나 중요한 결정이었는지 알 수 있다. 기동 시간과 부작용 양쪽 문제. |
| **`createBean`이 여러 단계로 쪼개진 이유** | 우리 `createBean()`은 20줄이고 Spring은 인스턴스화·프로퍼티 주입·초기화 콜백·후처리로 나뉜다. `BeanPostProcessor`가 끼어들 자리를 만들기 위해서다 — **확장점은 단계를 쪼개야 생긴다**는 것을 실물로 확인. |
| **3단계 캐시의 실체** | Day 7에서 "필드 주입은 미완성 참조를 먼저 넘길 수 있다"고 설명만 했다. 실제 자료구조 세 개가 어떤 순서로 조회되는지 보면 "왜 세 개나 필요한가"(프록시 생성 시점 때문)까지 이해할 수 있다. |
| **우리의 단순화가 무엇을 포기했는지** | 기능 목록을 세는 것이 아니라, **각 기능이 어떤 요구에서 생겨났는지**를 적는다. 그것이 "Spring은 복잡하다"와 "Spring은 이런 이유로 복잡하다"의 차이. |

### 완료 기준
`02-IoC-DI-내부.md`에 대조표가 채워지고, 3단계 캐시의 동작을 **자기 언어로** 설명한 절이 들어간다.
Day 7의 학습 로그에 적은 예측(개념 수준 이해)이 맞았는지도 검증한다.

---

## 3. Day 15 — 웹 계층 내부 대조

### 읽을 클래스와 대조할 우리 코드

| Spring | mini-spring | 볼 것 |
|--------|-------------|-------|
| `DispatcherServlet#doDispatch` | `DispatcherHandler#dispatch` | **단계별 1:1 대응표** |
| `RequestMappingHandlerMapping` | `HandlerMapping` | 매핑 등록·조회 |
| `RequestMappingInfo` / `PathPattern` | 동명 클래스 | 조건 축이 몇 개인지 |
| `HandlerAdapter` | **없음** | 왜 별도 추상화가 필요한가 |
| `HandlerMethodArgumentResolver` | 동명 인터페이스 | 구현체 개수와 종류 |
| `HandlerExceptionResolver` / `ExceptionHandlerExceptionResolver` | `ExceptionHandlerRegistry` | 예외 처리 위임 구조 |
| `HandlerInterceptor` | **없음** | 어디에 끼어드는가 |
| `ViewResolver` / `HttpMessageConverter` | **없음** | 반환값이 응답이 되는 경로 |

- [ ] `doDispatch()`를 한 줄씩 읽으며 **우리 `dispatch()`의 어느 줄에 해당하는지** 표로 만든다
- [ ] 우리가 생략한 단계마다 "이게 없으면 무엇을 못 하는가"를 적는다
- [ ] **`HandlerAdapter`가 왜 있는가**를 특히 파고든다
  - 우리는 핸들러가 `HandlerMethod` 한 종류뿐이라 필요 없었다
  - Spring은 어노테이션 방식·함수형 라우팅·옛 `Controller` 인터페이스를 모두 지원해야 한다
  - **"종류가 하나면 추상화가 필요 없다"**는 것을 우리 코드가 증명한다
- [ ] 서블릿 기반과 `HttpHandler` 기반의 차이가 본질적인지 표면적인지 판단하고 근거를 적는다
      (Spring WebFlux의 `DispatcherHandler`와도 비교)
- [ ] 산출물: **`docs/analysis/03-웹-계층-내부.md`**

### 학습해야 할 개념·원리

| 개념 | 왜 배우는가 |
|------|-------------|
| **추상화는 종류가 둘 이상일 때 생긴다** | `HandlerAdapter`가 가장 좋은 예다. 우리 코드에 그것이 없는 이유를 설명할 수 있다면 "언제 인터페이스를 만들어야 하는가"에 대한 답을 얻은 것이다. 반대로 우리가 만든 `HandlerMethodArgumentResolver`는 종류가 셋이라 필요했다. |
| **`HttpMessageConverter`와 콘텐츠 협상** | 우리는 문자열만 돌려준다. Spring은 `Accept` 헤더를 보고 JSON·XML을 고른다. 반환값이 응답 본문이 되기까지 몇 단계가 더 있는지. |
| **인터셉터가 끼어드는 자리** | `preHandle`/`postHandle`/`afterCompletion`이 `doDispatch`의 어느 지점인지 확인. 프론트 컨트롤러의 이점(공통 처리를 한 곳에)이 구체적 기능으로 어떻게 실현되는지. |
| **`@ControllerAdvice`가 필요했던 이유** | Day 12에서 컨트롤러 범위로 제한해봤기 때문에 불편을 이미 겪었다. Spring이 이를 어떻게 전역으로 확장했는지 확인. |

### 완료 기준
`doDispatch()` ↔ 우리 `dispatch()` 대응표가 완성되고, 생략한 단계마다 "없으면 못 하는 것"이 적힌다.

---

## 4. Day 16 — 성능 측정 + 종합 (= M4)

### 4.1 성능 측정

- [ ] `benchmarks` 모듈 생성 — **JMH** 사용
  > **왜 손으로 짠 반복문이 아니라 JMH인가**: JIT 최적화, 죽은 코드 제거, 워밍업 부족 때문에
  > 직접 짠 마이크로벤치마크는 자주 **틀린 숫자**를 준다. JMH는 그 함정들을 막으려고 존재한다.
  > "측정을 잘못하면 잘못된 결론을 확신하게 된다"는 것도 배울 거리 —
  > 벤치마크를 손으로 짜서 JMH 결과와 얼마나 다른지 비교해보면 더 좋다.

- [ ] 측정 항목
  1. **리플렉션 호출 vs 직접 호출** — Phase 1에서 "리플렉션은 느리다"고 배운 것을 숫자로.
     `setAccessible(true)` 유무 차이도 함께
  2. **`Method` 객체 캐싱 유무** — 매번 `getDeclaredMethod()` vs 미리 찾아둔 것.
     우리가 `HandlerMethod`에 `Method`를 담아둔 이유
  3. **컨테이너 기동 시간** — 빈 10개/100개/1000개 스캔 + 생성.
     mini-spring vs Spring(가능하면)
  4. **요청 처리 처리량** — mini-spring `DispatcherHandler` (HTTP 제외한 순수 디스패치)
- [ ] 결과를 표와 함께 **해석**한다. 숫자만 적는 것은 의미가 없다
      — "그래서 캐싱이 왜 필요한가", "기동 시간이 빈 개수에 어떻게 비례하는가"
- [ ] 산출물: **`docs/analysis/04-성능-측정.md`**

### 4.2 종합 문서

- [ ] **`docs/analysis/00-종합.md`** — Phase 4의 입구이자 결론
  - 세 Phase에서 반복해서 나타난 설계 패턴 정리
    (학습 로그 말미에 이미 표로 정리해둔 것을 확장)
  - **"Spring은 왜 그렇게 생겼는가"**를 한 페이지로
  - 우리가 Spring과 **일부러 다르게 둔 선택** 3가지의 재평가 —
    소스를 읽고 나서도 여전히 그 판단이 옳다고 보는가?
  - 다음에 만든다면 무엇을 다르게 할 것인가

### 4.3 마무리

- [ ] `README.md`에 Phase 4 산출물 링크와 분석 요약 추가
- [ ] `docs/learning-log.md`에 Day 13~16 기록
- [ ] 커밋 후 **`M4` 태그**

### 학습해야 할 개념·원리

| 개념 | 왜 배우는가 |
|------|-------------|
| **마이크로벤치마크는 왜 어려운가** | JIT 워밍업, 죽은 코드 제거, 상수 폴딩. 측정 대상이 통째로 최적화되어 사라지면 "무한히 빠르다"는 결과가 나온다. **틀린 측정은 무측정보다 나쁘다.** |
| **리플렉션 비용의 실제 크기** | Phase 1에서 "느리다"고만 배웠다. 숫자를 보면 "얼마나, 어디서" 느린지 알게 되고, Spring이 어디를 캐싱하는지 이해된다. 그리고 대개 **네트워크·DB에 비하면 무시할 수준**이라는 것도 함께 봐야 균형 잡힌 판단이 된다. |
| **기동 시간과 스캔 범위** | 빈 개수에 따라 기동 시간이 어떻게 늘어나는지. `@ComponentScan`의 basePackage를 좁히라는 조언의 근거. |
| **성능 이야기는 근거와 함께** | "Spring은 무겁다"는 말을 숫자 없이 하지 않게 되는 것이 이번 Day의 진짜 목표. |

### 완료 기준 (= M4 마일스톤)
`docs/analysis/` 아래 문서 5개가 채워지고, 각 문서의 Spring 코드 인용에 **버전 태그와 경로**가
붙어 검증 가능하다. 벤치마크는 `.\gradlew.bat :benchmarks:jmh`로 재현된다.

---

## 5. Phase 4 전체 체크리스트 요약

| Day | 산출물 | 핵심 학습 개념 |
|-----|--------|----------------|
| 13 | 예제 앱 2개 + `01-예제-앱-비교.md` | `main()`이 사라진 자리, 의존성의 무게, `@RestController`의 정체 |
| 14 | `02-IoC-DI-내부.md` | ASM vs 클래스 로딩, 확장점은 단계를 쪼개야 생긴다, 3단계 캐시 실물 |
| 15 | `03-웹-계층-내부.md` | **추상화는 종류가 둘 이상일 때 생긴다**(`HandlerAdapter`), 인터셉터의 자리 |
| 16 | `04-성능-측정.md` + `00-종합.md` | 마이크로벤치마크의 함정, 리플렉션 비용의 실제 크기 |

---

## 6. 리스크와 대비

| 리스크 | 대비 |
|--------|------|
| Spring 소스가 커서 길을 잃는다 | **읽을 클래스를 미리 목록화**했다. 목록 밖으로는 나가지 않는다. 호출 스택을 따라가되 깊이 2단계까지만 |
| JMH Gradle 플러그인 설정에서 막힌다 | 하루를 넘기면 손으로 짠 하네스(워밍업 + 다회 측정 + 중앙값)로 대체하고, **그 한계를 문서에 명시**한다 |
| Spring Boot 예제 모듈이 본체 빌드를 오염시킨다 | 루트 `subprojects` 블록의 공통 설정과 충돌하지 않는지 먼저 확인. 필요하면 `examples`/`benchmarks`를 별도 설정 그룹으로 분리 |
| 문서가 "Spring 코드 받아쓰기"가 된다 | 각 절은 **"우리 코드의 어디에 해당하는가"로 시작**한다. 인용은 대조를 위한 것이지 설명 그 자체가 아니다 |

---

## 7. 학습 기록 방식

Phase 1~3과 동일하게 `docs/learning-log.md`에 기록하되, Phase 4는 성격이 다르다.
지금까지가 "만들며 배운 것"이었다면 이번엔 **"읽고 나서 바뀐 생각"**을 적는다.

특히 다음 세 가지는 반드시 재평가한다 — 모두 진행 중에 **일부러 Spring과 다르게 둔** 선택이다.

1. 타입 조회 tie-break에서 정확 일치를 `@Primary`보다 우선한 것
2. `@ExceptionHandler`의 기본 응답 상태를 200이 아니라 500으로 둔 것
3. `boolean` 변환에서 `true`/`false` 외의 값을 거절한 것

소스를 읽고 나서도 같은 판단인가? 생각이 바뀌었다면 무엇 때문인가?
**자기 판단을 근거와 함께 뒤집을 수 있는 것**이 이 프로젝트 전체에서 가장 남길 만한 습관이다.
