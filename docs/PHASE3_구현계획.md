# Phase 3 구현 계획 — 웹 계층 (@Controller + 디스패처)

> **프로젝트**: mini-spring (경량 Spring 프레임워크 직접 구현)
> **Phase 3 목표(M3)**: 브라우저에서 `GET /hello?name=kim`을 호출하면 컨테이너가 관리하는
> 컨트롤러 빈의 메서드가 실행되어 응답이 돌아온다
> **주 목적**: Phase 1~2와 동일 — "왜 이렇게 동작하는가"의 이해가 우선.

> ⚠️ **이 문서의 결함 기록 (2026-07-20 추가)**
>
> Phase 2 계획서와 마찬가지로, **원본 스프린트 계획서를 읽지 못한 상태**에서 작성했다.
>
> - **누락**: 원본 7/16 항목은 "응답 직렬화(문자열/**간단 JSON**) 및 파라미터 바인딩 기초"인데,
>   아래 계획은 JSON을 범위 밖으로 뺐다. → **5장 뒤에 보강함**
> - **불필요했던 질문**: 웹 서버 기반을 "서블릿이냐 JDK 내장이냐" 물었으나,
>   원본 3장 기술 스택에 이미 `com.sun.net.httpserver.HttpServer`로 지정되어 있었다.
>   (결론은 같았지만 정해진 것을 다시 물은 셈)

---

## 0. 출발점과 이번 Phase의 문제의식

Phase 2(M2, tag `M2`)까지 컨테이너는 이만큼 왔다.

```java
BeanFactory factory = new BeanFactory("com.minispring.sample");
MemberService service = factory.getBean(MemberService.class);   // 생성도, 연결도 컨테이너가
```

객체를 만들고 이어주는 일은 끝났다. 그런데 **아무도 이 객체들을 호출하지 않는다.**
Phase 3은 바깥 세계(HTTP 요청)와 컨테이너 안의 빈을 잇는다.

핵심 질문은 하나다. **"`GET /hello`라는 문자열이 어떻게 자바 메서드 호출이 되는가?"**
Spring MVC의 `DispatcherServlet`이 하는 일이 정확히 이것이고, 우리가 재현할 것도 이것이다.

### 0.1 확정 범위

| 항목 | 결정 |
|------|------|
| 웹 기반 | **JDK 내장 `com.sun.net.httpserver.HttpServer`** (`jdk.httpserver` 모듈) |
| 핵심 | `@Controller` 스캔 + `@RequestMapping` 핸들러 매핑 + 디스패처 |
| 인자 바인딩 | `@PathVariable`, `@RequestParam` + 간단한 타입 변환 |
| 예외 처리 | `@ExceptionHandler` |
| 일정 | Day 9~12 (하루 한 주제, 하루 한 커밋) |

> **왜 서블릿을 쓰지 않는가**
> Spring MVC의 `DispatcherServlet`은 Servlet API(`jakarta.servlet`) 위에 선다. 그것을 쓰려면
> 외부 의존성이 들어오고, Phase 1부터 지켜온 **"본체 코드는 순수 JDK만"** 제약이 깨진다.
> JDK에 내장된 `HttpServer`를 쓰면 의존성 0개를 유지하면서도 **실제 HTTP로 동작을 확인**할 수 있다.
>
> 잃는 것: 서블릿 컨테이너의 생명주기, 필터 체인, `ServletContext` 같은 개념은 다루지 못한다.
> 얻는 것: "디스패처"의 본질이 **서블릿이라는 것과 무관하다**는 사실. 요청을 받아 핸들러를 찾고
> 인자를 채워 호출하는 구조는 서블릿이든 `HttpHandler`든 Netty든 똑같다.
> 그래서 클래스 이름도 `DispatcherServlet`이 아닌 **`DispatcherServlet`**로 짓는다
> (참고: 서블릿을 쓰지 않는 Spring WebFlux는 같은 역할의 클래스를 `DispatcherHandler`라고 부른다.
> 우리는 스프린트 계획서 4장·7/15 항목의 표기를 따라 `DispatcherServlet`으로 짓는다.)

> **범위 제한 (일부러 하지 않는 것)**
> - **JSON 직렬화 / `@ResponseBody`**: 핸들러는 `String` 본문을 돌려준다. 순수 JDK로 JSON을
>   직접 짜는 것은 하루를 통째로 쓰는 작업이라 이번 범위에서 뺀다.
> - **뷰 리졸버 / 템플릿 엔진**: 문자열 응답만. `ViewResolver`는 개념만 언급한다.
> - **필터 / 인터셉터**: 요청 전후 훅은 없다.
> - **정적 리소스 서빙, 파일 업로드, HTTPS**: 범위 밖.

---

## 1. Day 9 — 웹 모듈 생성 + 핸들러 매핑

### 작업 내용

- [ ] `mini-spring-web` 모듈 생성
  - `settings.gradle.kts`에 `include("mini-spring-web")`
  - `mini-spring-web/build.gradle.kts`에 `implementation(project(":mini-spring-core"))`
  - **의존 방향 확인 실험**: core의 `build.gradle.kts`에 web 의존을 넣어보고 Gradle이
    순환 의존으로 빌드를 거부하는 것을 눈으로 볼 것 (Phase 1에서 적어둔 "core → web은 불가"의 검증)
  - 공통 설정(Java 21 toolchain, UTF-8, JUnit)이 두 모듈에 중복되므로 루트 `build.gradle.kts`의
    `subprojects` 블록으로 추출
- [ ] `build.gradle.kts`에 **`-parameters` 컴파일 옵션 추가**
  - Phase 2 Day 8에서 "여유가 있으면"으로 미뤄둔 것이 여기서 필수가 된다.
    `@RequestParam String name`처럼 이름을 생략했을 때 파라미터 이름을 읽어야 하기 때문.
    옵션이 없으면 `arg0`이 되어 바인딩이 불가능하다.
- [ ] 어노테이션 정의
  ```java
  @Component                                  // 메타 어노테이션 — Day 8 재귀 탐색이 그대로 동작
  @Target(TYPE) @Retention(RUNTIME)
  public @interface Controller { String value() default ""; }

  @Target(METHOD) @Retention(RUNTIME)
  public @interface RequestMapping {
      String value();                          // 경로 패턴
      HttpMethod[] method() default {};        // 비어 있으면 모든 메서드 허용
  }
  ```
- [ ] `HttpMethod` enum (GET, POST, PUT, DELETE, PATCH …)
- [ ] `HandlerMethod` — (빈 인스턴스, `Method`) 쌍. Spring과 같은 이름·같은 역할
- [ ] `RequestMappingInfo` — (경로 패턴, 허용 HTTP 메서드). 값 객체
- [ ] `HandlerMapping` — 컨테이너에서 `@Controller` 빈을 모아 매핑 테이블을 만들고, 요청을 조회
- [ ] **core에 `getBeansWithAnnotation(Class<? extends Annotation>)` 추가**
  (Phase 2 계획서 7장에서 예고한 지점)
- [ ] 경로 패턴 → 정규식 변환: `/users/{id}` → `^/users/([^/]+)$` + 변수명 순서 보관
- [ ] 매핑 우선순위: **정적 경로가 경로 변수 패턴을 이긴다**
  (`/users/me`와 `/users/{id}`가 둘 다 있으면 `/users/me`는 전자로)
- [ ] JUnit 테스트: 매핑 등록, 조회, 우선순위, 중복 매핑 시 예외

### 학습해야 할 개념·원리

| 개념 | 왜 배우는가 |
|------|-------------|
| **모듈 의존 방향을 빌드가 강제한다** | Phase 1에서 "web → core는 가능, core → web은 불가"라고 적어두기만 했다. 실제로 반대 방향을 넣어보면 Gradle이 거부한다. 계층을 지키는 것이 규율이 아니라 **구조**가 되는 경험. |
| **`@Controller`는 `@Component`다** | Day 8에 만든 메타 어노테이션 재귀 탐색이 아무 수정 없이 동작한다. 컨트롤러도 결국 그냥 빈이다 — 특별한 종류의 객체가 아니라 **특별한 어노테이션이 붙은 평범한 빈**. |
| **`-parameters`와 리플렉션의 한계** | 자바 컴파일러는 기본적으로 파라미터 이름을 클래스 파일에서 **버린다**. 이름 기반 바인딩을 하려면 컴파일 옵션으로 남겨야 한다. Spring Boot가 이 옵션을 기본으로 켜주는 이유. |
| **핸들러 매핑은 결국 Map 조회** | "`GET /hello` → 어떤 메서드"를 정하는 것이 웹 프레임워크의 심장인데, 실체는 `Map<RequestMappingInfo, HandlerMethod>`다. 마법처럼 보이던 것이 자료구조 하나로 환원된다. |
| **패턴 매칭의 우선순위 설계** | `/users/me`와 `/users/{id}`가 충돌할 때 무엇을 고를 것인가. "더 구체적인 것이 이긴다"는 규칙은 Phase 2의 `@Qualifier` > `@Primary`와 **같은 원리**다. |

### 완료 기준
`@Controller` 빈들을 스캔해 `Map<RequestMappingInfo, HandlerMethod>`를 만들고,
`("GET", "/users/42")`로 조회하면 올바른 `HandlerMethod`와 경로 변수 `{id: "42"}`가 나온다.
아직 HTTP는 없다.

---

## 2. Day 10 — 디스패처 + HttpServer 기동 (첫 응답)

**브라우저에서 처음으로 동작을 보는 날.**

### 작업 내용

- [ ] `HttpRequest` / `HttpResponse` 추상화 — `com.sun.net.httpserver`의 타입을 그대로 쓰지 않고 한 겹 감싼다
  - 이유: 프레임워크 코드가 특정 HTTP 구현에 묶이지 않게 하기 위함.
    Spring이 `HttpServletRequest`를 직접 노출하지 않고 추상화를 두는 것과 같은 판단
- [ ] `DispatcherServlet` 구현 — Spring MVC `DispatcherServlet.doDispatch()`의 축소판
  ```
  요청 수신
    → HandlerMapping으로 HandlerMethod 조회
    → (없으면 404, 경로는 있는데 메서드가 다르면 405)
    → 인자 바인딩 (Day 11에서 채운다. 지금은 인자 없는 메서드만)
    → 리플렉션으로 invoke
    → 반환값을 응답 본문으로 기록
  ```
- [ ] `WebServer` — `HttpServer`를 띄우고 `DispatcherServlet`를 연결. `start()` / `stop()`
- [ ] 상태 코드 처리: 200 / 404 / 405, 그리고 핸들러가 예외를 던지면 500
- [ ] 문자 인코딩: 응답에 `charset=UTF-8` 명시 (한글 응답 확인)
- [ ] JUnit 테스트: **포트 0으로 실제 서버를 띄우고** `java.net.http.HttpClient`로 요청
  (JDK 11+ 내장 클라이언트라 의존성이 늘지 않는다)

> **포트 0의 의미**: OS가 비어 있는 포트를 자동 할당한다. 테스트가 고정 포트를 쓰면
> CI에서 충돌하거나 로컬에서 이미 뜬 서버와 부딪힌다. 서버를 띄우는 테스트의 기본 관례.

### 학습해야 할 개념·원리

| 개념 | 왜 배우는가 |
|------|-------------|
| **프론트 컨트롤러 패턴** | 모든 요청이 **하나의 진입점**을 지난다. 경로마다 진입점이 따로 있는 구조(옛 서블릿 방식)와 비교하면, 공통 처리(로깅·인증·예외)를 한 곳에 둘 수 있다는 이점이 명확해진다. `DispatcherServlet`이라는 이름의 뜻 그대로 — **받아서 나눠주는 것**이 전부. |
| **디스패처는 서블릿이 아니어도 된다** | 우리는 `HttpHandler` 위에 올린다. 요청을 받아 핸들러를 찾고 인자를 채워 호출하는 구조는 기반 기술과 무관하다. Spring WebFlux의 `DispatcherHandler`가 서블릿 없이 같은 일을 하는 이유. |
| **HTTP 상태 코드는 설계다** | 404(경로 없음)와 405(경로는 있으나 메서드 불일치)를 구분하려면 매핑 조회를 두 단계로 해야 한다. "구현이 쉬운 대로" 두면 전부 404가 된다 — **에러 응답의 정확도도 프레임워크의 품질**. |
| **싱글톤 빈과 동시성 (실전)** | `HttpServer`는 여러 스레드로 요청을 처리한다. 컨트롤러 빈은 싱글톤이므로 **여러 스레드가 같은 인스턴스를 동시에 호출**한다. Phase 1에서 개념으로만 적었던 "싱글톤 빈은 무상태로"가 여기서 실제 위험이 된다. 컨트롤러에 인스턴스 필드로 카운터를 두고 동시 요청을 보내 깨지는 것을 실험해볼 것. |

### 완료 기준
```java
@Controller
public class HelloController {
    @RequestMapping("/hello")
    public String hello() { return "안녕하세요"; }
}
```
서버를 띄우고 브라우저나 `HttpClient`로 `GET /hello`를 호출하면 200과 함께 `안녕하세요`가 온다.
없는 경로는 404, 허용되지 않은 메서드는 405.

---

## 3. Day 11 — 인자 바인딩 (@PathVariable / @RequestParam)

### 작업 내용

- [ ] 어노테이션 정의: `@PathVariable`, `@RequestParam`
  - 둘 다 `value()`를 비워두면 **파라미터 이름**을 쓴다 (Day 9의 `-parameters` 옵션이 여기서 값을 한다)
  - `@RequestParam`은 `required()`와 `defaultValue()`를 갖는다
- [ ] `HandlerMethodArgumentResolver` 인터페이스 — Spring과 같은 이름·같은 구조
  ```java
  public interface HandlerMethodArgumentResolver {
      boolean supports(Parameter parameter);
      Object resolve(Parameter parameter, RequestContext context);
  }
  ```
- [ ] 구현체: `PathVariableArgumentResolver`, `RequestParamArgumentResolver`,
      그리고 `HttpRequest` 자체를 받고 싶을 때를 위한 `RequestArgumentResolver`
- [ ] `DispatcherServlet`가 리졸버 **목록**을 순회하며 첫 번째로 `supports`하는 것에 위임
- [ ] `TypeConverter` — `String` → `int`, `long`, `boolean`, `double`, `String`, enum
- [ ] 쿼리 문자열 파싱: `?name=kim&age=20`, URL 디코딩(한글 파라미터!), 값 없는 키 처리
- [ ] 예외 설계: 필수 파라미터 누락(400), 타입 변환 실패(400)
- [ ] JUnit 테스트: 경로 변수, 쿼리 파라미터, 타입 변환, 기본값, 누락 시 400, **한글 파라미터**

> **Windows·한글 주의**: 쿼리 문자열도 퍼센트 인코딩된다. Phase 1 Day 3의 클래스패스 스캔에서
> 겪은 것과 **같은 함정**이 다시 나온다. `URLDecoder.decode(value, UTF_8)`을 빠뜨리면
> 한글 파라미터가 깨진다. 이번에는 미리 알고 있으니 테스트부터 쓸 것.

### 학습해야 할 개념·원리

| 개념 | 왜 배우는가 |
|------|-------------|
| **전략 패턴과 확장 개방** | 리졸버를 인터페이스 **목록**으로 두면 새 바인딩 방식(`@RequestHeader`, `@CookieValue`)을 추가할 때 `DispatcherServlet`를 고치지 않아도 된다. Spring이 `HandlerMethodArgumentResolver`를 25개 넘게 갖고도 코어가 안정적인 이유. Phase 2의 `ConstructorResolver` 분리와 같은 발상. |
| **"어떻게 호출할지"를 런타임에 조립한다** | 메서드 시그니처를 리플렉션으로 읽고, 파라미터마다 값을 만들어 `Object[]`를 채워 `invoke`한다. Phase 2에서 생성자 파라미터에 빈을 채운 것과 **완전히 같은 구조** — 채우는 재료가 빈에서 요청 데이터로 바뀌었을 뿐. |
| **타입 변환은 왜 별도 추상화인가** | HTTP는 전부 문자열이다. 자바 메서드는 타입이 있다. 그 사이를 잇는 층이 필요하다. 우리 `TypeConverter`는 `if-else` 몇 줄이지만, Spring이 `ConversionService`라는 큰 추상화를 갖는 이유(커스텀 타입, 포맷, 컬렉션)를 가늠해볼 것. |
| **`-parameters`의 실전 효과** | 옵션을 껐다 켜보며 `parameter.getName()`이 `arg0`과 `name` 사이를 오가는 것을 확인. Phase 2에서 개념으로만 남겨둔 것을 눈으로 본다. |

### 완료 기준
```java
@RequestMapping("/users/{id}")
public String find(@PathVariable Long id, @RequestParam(defaultValue = "ko") String lang) { ... }
```
`GET /users/42?lang=en` → `id=42L`(long으로 변환됨), `lang="en"`.
`lang`을 빼면 `"ko"`. `/users/abc`처럼 변환 불가면 400.

---

## 4. Day 12 — 예외 처리 + 마무리 (= M3)

### 작업 내용

- [ ] `@ExceptionHandler(Exception.class)` 정의 — 컨트롤러 안의 메서드에 붙인다
- [ ] `ExceptionHandlerRegistry` — 예외 타입 → 핸들러 메서드 매핑
- [ ] **가장 가까운 상위 타입**을 고르는 규칙
  - `IllegalArgumentException`이 던져졌을 때 `@ExceptionHandler(RuntimeException.class)`와
    `@ExceptionHandler(Exception.class)`가 둘 다 있으면 **더 구체적인 쪽**이 이긴다
  - 상속 거리를 세어 정렬한다 — Phase 2의 "정확 일치 우선"과 같은 결의 규칙
- [ ] `DispatcherServlet`에서 핸들러 호출을 `try-catch`로 감싸 위임
- [ ] `InvocationTargetException` 언래핑 — 리플렉션으로 호출하면 실제 예외가 한 겹 싸여 온다.
      벗기지 않으면 `@ExceptionHandler(IllegalArgumentException.class)`가 절대 매칭되지 않는다
- [ ] 상태 코드 지정 수단 (`@ResponseStatus` 또는 핸들러가 상태를 담은 응답 객체를 반환)
- [ ] 핸들러가 없는 예외는 500 + 스택트레이스 로깅
- [ ] JUnit 테스트: 예외 → 커스텀 응답, 구체 타입 우선, 핸들러 없으면 500
- [ ] `README.md` 갱신 (Phase 3 사용법, 모듈 구조, 범위 제한)
- [ ] `docs/learning-log.md`에 Day 9~12 기록
- [ ] 커밋 후 **`M3` 태그**

### 학습해야 할 개념·원리

| 개념 | 왜 배우는가 |
|------|-------------|
| **리플렉션 호출의 예외는 한 겹 싸여 온다** | `Method.invoke()`는 대상이 던진 예외를 `InvocationTargetException`으로 감싼다. Phase 1 Day 4에서 이미 만난 문제인데, 여기서는 **벗기지 않으면 기능 자체가 동작하지 않는다**. 같은 함정을 다른 맥락에서 다시 만나는 경험. |
| **예외 핸들러 선택도 "더 구체적인 것이 이긴다"** | Phase 2의 `@Qualifier` > `@Primary`, Day 9의 정적 경로 > 경로 변수 패턴과 **같은 규칙**이 세 번째로 나온다. 프레임워크 설계의 반복되는 원리. |
| **관심사의 분리로서의 예외 처리** | 컨트롤러 메서드가 정상 흐름만 쓰고 예외 처리는 다른 메서드로 빠지면 코드가 읽기 쉬워진다. `@ControllerAdvice`가 이것을 클래스 단위로 확장한 것(우리는 구현하지 않되 개념만). |
| **프레임워크의 "마지막 방어선"** | 어떤 핸들러도 못 잡은 예외를 500으로 바꿔 응답하지 않으면 커넥션이 그냥 끊긴다. 사용자에게 무엇이 보이는지까지가 프레임워크의 책임. |

### 완료 기준 (= M3 마일스톤)
```java
@Controller
public class HelloController {
    @RequestMapping("/hello")
    public String hello(@RequestParam String name) {
        if (name.isBlank()) throw new IllegalArgumentException("이름이 필요합니다");
        return "Hello, " + name;
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public String handle(IllegalArgumentException e) { return "오류: " + e.getMessage(); }
}
```
`GET /hello?name=kim` → 200 `Hello, kim`
`GET /hello?name=` → 400 `오류: 이름이 필요합니다`
`GET /없는경로` → 404 / `POST /hello` → 405
전체 테스트가 `.\gradlew.bat test`로 통과.

---

## 5. Phase 3 전체 체크리스트 요약

| Day | 산출물 | 핵심 학습 개념 |
|-----|--------|----------------|
| 9 | 웹 모듈, `@Controller`/`@RequestMapping`, `HandlerMapping` | 모듈 의존 방향, `-parameters`, 매핑은 결국 Map |
| 10 | `DispatcherServlet`, `WebServer` | **프론트 컨트롤러**, 상태 코드 설계, 싱글톤과 동시성(실전) |
| 11 | 인자 리졸버, `TypeConverter` | 전략 패턴, 리플렉션 호출 조립, HTTP는 전부 문자열 |
| 12 | `@ExceptionHandler` | `InvocationTargetException` 언래핑, "구체적인 것이 이긴다" |

---

## 6. core 모듈에 생기는 변화

Phase 3은 web 모듈이 주무대지만 core도 한 군데 손댄다.

- **`BeanFactory.getBeansWithAnnotation(Class<? extends Annotation>)` 추가**
  - `@Controller`가 붙은 빈을 전부 찾아야 매핑 테이블을 만들 수 있다
  - Phase 2 계획서 7장에서 "Phase 3에서 필요해질 것"으로 예고한 그 메서드다.
    예고가 맞았는지 확인하고 학습 로그에 남길 것
  - 메타 어노테이션까지 인정할지(`@Controller`를 메타로 갖는 커스텀 어노테이션) 결정할 것 —
    Day 8의 `AnnotationUtils`를 일반화하면 된다

기존 Phase 1~2 테스트 71개는 **전부 그대로 통과해야 한다.** 이것이 안전망이다.

---

## 7. Phase 4를 위한 준비

Phase 4는 "실제 Spring과의 비교 분석 문서"다. Phase 3을 진행하며 다음을 메모해둘 것:

- 우리 `DispatcherServlet`와 Spring `DispatcherServlet.doDispatch()`의 단계별 대응표
- 우리가 **생략한 단계**들: `HandlerInterceptor`, `HandlerAdapter`, `ViewResolver`,
  `LocaleResolver`, `MultipartResolver` — 각각이 왜 필요한지
- `HandlerAdapter`가 왜 별도 추상화인지 (우리는 `HandlerMethod` 한 종류뿐이라 필요 없었다.
  Spring은 함수형 라우팅, 옛 `Controller` 인터페이스 등 여러 핸들러 종류를 지원해야 한다)
- 서블릿 기반과 `HttpHandler` 기반의 차이가 **본질적인가, 표면적인가**

---

## 8. 학습 기록 방식

Phase 1~2와 동일하게 `docs/learning-log.md`에 그날 배운 원리를 자기 언어로 남긴다.
Phase 3에도 **사후 검증할 예측**이 있다:

1. Phase 2에서 "`@Controller`는 `@Component`를 메타 어노테이션으로 가지므로 Day 8의 재귀 탐색이
   그대로 재사용된다"고 적었다 → 정말 수정 없이 동작했는가?
2. Phase 2에서 "`getBeansWithAnnotation` 같은 조회가 필요해질 것"이라고 적었다 → 맞았는가,
   그리고 예상한 형태였는가?

그리고 이번 Phase에는 **같은 원리가 반복해서 나타나는** 것을 관찰할 기회가 있다.
"더 구체적인 것이 이긴다"는 규칙이 경로 매칭·예외 핸들러 선택에서 다시 나오고,
"퍼센트 인코딩 디코딩"이 클래스패스에 이어 쿼리 문자열에서 다시 나온다.
**프레임워크 설계에 반복되는 패턴**을 정리하면 Phase 4 문서의 좋은 축이 된다.

---

## 9. (뒤늦게 보강) 응답 직렬화 — 간단 JSON

> 원본 스프린트 계획서 Phase 3 / 7/16(목) "응답 직렬화(문자열/간단 JSON)" 항목.
> 위 계획에서 "JSON은 하루를 통째로 쓰는 작업"이라며 제외했으나, 실제로는 반나절 분량이었다.

### 작업 내용

- [x] `web/JsonSerializer.java` — 순수 JDK로 직렬화
  - null / 문자열 / 숫자 / 불리언 / enum / 배열 / `Collection` / `Map` / **record** / getter 객체
  - 문자열 이스케이프(`"`, `\`, 제어문자), NaN·Infinity → `null`
  - **순환 참조 탐지** (`IdentityHashMap` 기반 방문 표시)
- [x] `HttpResponse`에 `contentType` 추가 — 문자열은 `text/plain`, 객체는 `application/json`
- [x] `DispatcherServlet.toResponse()`: 반환값이 `String`이면 그대로, 그 외 객체는 JSON
- [x] 예제 앱에서 손으로 문자열을 조립하던 `format()` 제거
- [x] 테스트 14개

### 학습해야 할 개념·원리

| 개념 | 왜 배우는가 |
|------|-------------|
| **어노테이션이 필요 없는 경우도 있다** | Spring은 `@ResponseBody` 유무와 `Accept` 헤더로 JSON 여부를 정한다. 우리는 뷰가 없으므로 **"문자열이냐 아니냐"** 하나로 충분했다. 규칙이 하나뿐이면 그것을 표시할 어노테이션도 필요 없다 — Day 15의 "추상화는 종류가 둘 이상일 때 생긴다"와 같은 원리. |
| **이스케이프는 보안 문제이기도 하다** | 값에 `"`가 하나만 들어가도 JSON 구조가 깨진다. 사용자 입력이 그대로 들어오면 `{"name":"","admin":true}` 같은 식으로 **응답 구조를 바꿔치기**당할 수 있다. 테스트로 고정했다. |
| **`IdentityHashMap`을 쓰는 이유** | 순환 탐지는 `equals()`가 아니라 **"같은 객체인가"**로 판정해야 한다. 값이 같은 별개의 record 둘을 순환으로 오탐하면 안 되기 때문. |
| **방문 표시는 빠져나올 때 지운다** | 형제 노드가 같은 객체를 두 번 참조하는 것은 순환이 아니다. Phase 2 Day 7의 "공유 의존성 오탐"과 **정확히 같은 함정**이 세 번째 도메인에서 재현됐다. |
| **컴파일러는 주석 속 유니코드 이스케이프도 처리한다** | 주석에 백슬래시+`u`+네 자리를 쓰면 컴파일 에러가 난다. 자바는 파싱 **전에** 소스 전체를 치환하는데 그 단계는 주석을 구분하지 않는다. 실제로 이 함정에 걸렸다. |
| **여기서 멈추는 이유** | 날짜 포맷 정책, 커스텀 직렬화 등록, 필드 이름 전략, 역직렬화 — 이것들이 필요해지는 순간이 **Jackson을 쓰기 시작할 지점**이고, Spring이 `HttpMessageConverter`라는 층을 따로 둔 이유다. |

### 완료 기준
```java
@RequestMapping("/members/{id}")
public Member findById(@PathVariable Long id) {   // 객체를 그대로 반환
    return service.findById(id);
}
// → 200, Content-Type: application/json; charset=utf-8
//   {"id":1,"name":"kim","email":"kim@example.com"}
```
