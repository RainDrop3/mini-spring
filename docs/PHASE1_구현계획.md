# Phase 1 구현 계획 — 리플렉션·어노테이션 + IoC 컨테이너

> **프로젝트**: mini-spring (경량 Spring 프레임워크 직접 구현)
> **Phase 1 목표(M1)**: `@Component` 클래스를 스캔해 싱글톤으로 등록하고 `getBean()`으로 조회 가능
> **주 목적**: Spring의 내부 동작 원리를 코드로 직접 재현하며 **학습**하는 것. 기능 완성보다 "왜 이렇게 동작하는가"를 이해하는 것이 우선.

---

## 0. 환경 세팅

### 0.1 현재 환경 점검 결과

| 항목 | 상태 |
|------|------|
| JDK | ✅ Java 21.0.10 LTS 설치됨 |
| Gradle | ❌ 전역 미설치 → **Gradle Wrapper 사용** (전역 설치 불필요) |
| Git | 프로젝트 디렉토리가 아직 git 저장소 아님 → `git init` 필요 |

### 0.2 세팅 절차

1. **프로젝트 디렉토리 생성 및 Git 초기화**
   ```powershell
   mkdir mini-spring
   cd mini-spring
   git init
   ```

2. **Gradle Wrapper 확보** — 전역 Gradle 없이 진행하는 방법 (둘 중 하나):
   - **방법 A (권장)**: IntelliJ IDEA에서 `New Project > Java > Build system: Gradle` 로 생성하면 wrapper(`gradlew.bat`)가 자동 포함됨
   - **방법 B**: 이미 wrapper가 있는 다른 프로젝트나 [Gradle 배포판](https://gradle.org/install/)에서 한 번만 받아서 `gradle wrapper` 실행 후 커밋

   이후 모든 빌드는 `.\gradlew.bat build` / `.\gradlew.bat test` 로 실행.

3. **멀티모듈 구조 생성** — 계획서의 산출물(mini-spring-core / mini-spring-web)에 맞춰 처음부터 멀티모듈로 시작:

   ```
   mini-spring/
   ├── settings.gradle
   ├── build.gradle
   ├── gradlew.bat / gradle/
   ├── mini-spring-core/          # Phase 1~2: IoC 컨테이너, 어노테이션, DI
   │   ├── build.gradle
   │   └── src/
   │       ├── main/java/com/minispring/
   │       │   ├── annotation/    # @Component 등 어노테이션 정의
   │       │   ├── context/       # BeanFactory, ApplicationContext
   │       │   └── scanner/       # ComponentScanner
   │       └── test/java/com/minispring/
   └── mini-spring-web/           # Phase 3에서 생성 (지금은 core만)
   ```

   `settings.gradle`:
   ```groovy
   rootProject.name = 'mini-spring'
   include 'mini-spring-core'
   ```

   `mini-spring-core/build.gradle`:
   ```groovy
   plugins { id 'java' }
   java { toolchain { languageVersion = JavaLanguageVersion.of(21) } }
   repositories { mavenCentral() }
   dependencies {
       testImplementation 'org.junit.jupiter:junit-jupiter:5.10.2'
       testRuntimeOnly 'org.junit.platform:junit-platform-launcher'
   }
   test { useJUnitPlatform() }
   ```
   > **주의**: 의존성은 JUnit 5(테스트 전용)만 허용. 본체 코드는 순수 JDK만 사용 — 이것이 이 프로젝트의 핵심 제약이다. (Spring이 내부에서 쓰는 classgraph, ASM 같은 라이브러리도 쓰지 않고 직접 구현)

4. **.gitignore** 작성 (`.gradle/`, `build/`, `.idea/`, `*.iml`) 후 첫 커밋

### 0.3 학습 포인트 (환경 세팅 단계)

- **Gradle Wrapper의 존재 이유**: 팀원·CI가 동일한 Gradle 버전을 쓰도록 버전을 저장소에 고정하는 장치. Spring Boot 프로젝트가 전부 wrapper를 포함하는 이유.
- **멀티모듈 빌드**: 실제 Spring도 spring-core, spring-context, spring-web 등으로 모듈이 분리되어 있다. 왜 계층별로 모듈을 나누는지(의존 방향 강제: web → core는 가능, core → web은 불가) 생각해보기.
- **Java Toolchain**: 빌드 JDK와 실행 JDK를 분리 관리하는 Gradle 기능.

---

## 1. Day 1 — 리플렉션 API 실습

> 계획서상 7/1이지만 오늘(7/7)부터 시작하므로 "Day 1~4" 상대 일정으로 진행. Phase 1은 이미 지연된 상태이므로 Day 1~2를 하루에 압축하는 것도 고려.

### 작업 내용
`mini-spring-core`의 test 디렉토리에 학습용 테스트 코드를 작성하며 리플렉션 API를 손에 익힌다. (실습 코드도 JUnit 테스트로 작성하면 실행·검증·기록이 동시에 됨)

- [ ] `Class<?>` 객체 얻는 3가지 방법: `Foo.class`, `instance.getClass()`, `Class.forName("...")`
- [ ] 클래스 메타정보 조회: `getDeclaredFields()`, `getDeclaredMethods()`, `getDeclaredConstructors()`
- [ ] `getFields()` vs `getDeclaredFields()` 차이 확인 (상속 포함 public vs 해당 클래스 전체)
- [ ] 인스턴스 동적 생성: `getDeclaredConstructor().newInstance()`
- [ ] private 필드 접근: `setAccessible(true)` 후 `field.set(obj, value)`
- [ ] 어노테이션 조회: `isAnnotationPresent()`, `getAnnotation()`
- [ ] 리플렉션으로 메서드 호출: `method.invoke(obj, args)`

### 학습해야 할 개념·원리

| 개념 | 왜 배우는가 |
|------|-------------|
| **Class 객체와 메타데이터** | JVM은 클래스를 로드할 때 메타정보를 `Class` 객체로 만들어 메서드 영역에 보관한다. 리플렉션은 이 메타정보를 런타임에 읽는 API. Spring의 모든 마법(@Autowired, @Controller)의 출발점. |
| **클래스로더와 클래스 로딩 시점** | `Class.forName()`이 클래스를 "로드"한다는 것의 의미. 로딩→링크→초기화 단계. Day 3의 컴포넌트 스캔이 결국 클래스로더에게 "이 패키지의 클래스 파일들을 읽어달라"는 작업임을 이해하는 기반. |
| **`newInstance`와 접근 제어 우회** | Spring이 기본 생성자 없이도, private 생성자로도 빈을 만들 수 있는 이유. `setAccessible(true)`가 캡슐화를 깨는 것의 트레이드오프. |
| **리플렉션의 비용** | 일반 호출 대비 느린 이유(메서드 탐색, 접근 검사, 박싱). Spring이 리플렉션 결과를 캐싱하는 이유 — 우리도 Day 4에서 빈을 싱글톤 Map에 캐싱하는 것과 같은 맥락. |

### 완료 기준
리플렉션만으로 "클래스 이름 문자열 → 인스턴스 생성 → private 필드에 값 주입 → 메서드 호출"이 되는 테스트가 통과한다.

---

## 2. Day 2 — @Component 어노테이션 정의 + 샘플 클래스

### 작업 내용
- [ ] `annotation/Component.java` 정의:
  ```java
  @Target(ElementType.TYPE)
  @Retention(RetentionPolicy.RUNTIME)
  public @interface Component {
      String value() default "";   // 빈 이름 지정용 (Spring과 동일한 시그니처)
  }
  ```
- [ ] 테스트용 샘플 클래스 작성: `@Component` 붙은 클래스 2~3개(`MemberRepository`, `MemberService` 등)와 안 붙은 클래스 1개
- [ ] 리플렉션으로 `isAnnotationPresent(Component.class)` 판별 테스트 작성

### 학습해야 할 개념·원리

| 개념 | 왜 배우는가 |
|------|-------------|
| **`@Retention` 3가지 정책** | SOURCE(컴파일 시 제거, 예: @Override) / CLASS(클래스 파일엔 있지만 런타임 미노출, 기본값) / RUNTIME(리플렉션으로 조회 가능). **RUNTIME이 아니면 컨테이너가 어노테이션을 볼 수 없다** — 이것이 Spring의 모든 어노테이션이 RUNTIME인 이유. 일부러 CLASS로 바꿔서 스캔이 실패하는 것을 실험해볼 것. |
| **`@Target`** | 어노테이션 부착 위치 제한. @Component는 TYPE, @Autowired는 CONSTRUCTOR/FIELD/METHOD인 이유. |
| **어노테이션은 "마커+메타데이터"일 뿐** | 어노테이션 자체는 아무 동작도 하지 않는다. 동작은 그것을 **읽는 쪽**(컨테이너)이 만든다 — Spring 학습에서 가장 중요한 관점 전환. |
| **(심화) 메타 어노테이션** | Spring의 @Service, @Repository가 @Component를 메타 어노테이션으로 갖는 구조. Phase 1에서는 구현하지 않지만, 왜 `@Service` 붙은 클래스도 스캔되는지 원리만 이해. |

### 완료 기준
`@Component` 유무를 리플렉션으로 판별하는 테스트 통과. `@Retention(CLASS)`일 때 판별이 실패함을 실험으로 확인.

---

## 3. Day 3 — 컴포넌트 스캔 구현

Phase 1에서 **가장 어려운 날**. 여유 있게 시간을 배정할 것.

### 작업 내용
- [ ] `scanner/ComponentScanner.java` 구현: `scan(String basePackage)` → `Set<Class<?>>` 반환
- 구현 순서:
  1. 패키지명 → 경로 변환 (`com.example.demo` → `com/example/demo`)
  2. `ClassLoader.getResources(path)`로 해당 경로의 URL 획득
  3. 디렉토리(파일시스템)의 `.class` 파일을 재귀 순회
  4. 파일 경로 → FQCN(정규화된 클래스명) 역변환 후 `Class.forName()`
  5. `isAnnotationPresent(Component.class)`로 필터링
- [ ] 엣지 케이스 처리: 하위 패키지 재귀 스캔, 인터페이스/추상클래스/어노테이션 타입 제외
- [ ] JUnit 테스트: 샘플 패키지를 스캔해 @Component 클래스만 정확히 골라내는지 검증

> **범위 제한**: JAR 내부 스캔은 하지 않는다(파일시스템 디렉토리만). 실제 Spring은 JAR도 지원하지만 원리는 동일하므로 Phase 1 범위에서 제외 — 이런 범위 판단 자체가 설계 연습이다.

> **Windows 주의사항**: 경로 구분자(`\` vs `/`), 한글 경로의 URL 인코딩(`URLDecoder.decode()` 필요할 수 있음). 현재 작업 디렉토리에 한글이 포함되어 있으므로 반드시 테스트할 것.

### 학습해야 할 개념·원리

| 개념 | 왜 배우는가 |
|------|-------------|
| **클래스패스(classpath)의 실체** | "클래스패스"란 결국 클래스로더가 뒤지는 디렉토리/JAR 목록. `getResources()`가 무엇을 돌려주는지 직접 눈으로 확인하면 추상적이던 개념이 구체화된다. |
| **클래스로더 계층구조** | Bootstrap → Platform → Application ClassLoader. 위임(delegation) 모델. `Thread.currentThread().getContextClassLoader()`를 쓰는 이유. |
| **Spring의 실제 방식과의 차이** | 실제 Spring은 `Class.forName()`으로 클래스를 전부 로딩하지 않고 ASM으로 바이트코드 메타데이터만 읽는다(불필요한 클래스 초기화·static 블록 실행 방지). 우리는 단순화를 위해 `Class.forName(name, false, loader)`(초기화 지연) 정도로 타협 — **이 차이를 인지하는 것 자체가 학습 목표**. |
| **`Class.forName`의 initialize 파라미터** | 클래스 로딩과 초기화(static 블록 실행)의 분리. 스캔 단계에서 초기화까지 하면 어떤 부작용이 있는지. |

### 완료 기준
`new ComponentScanner().scan("com.minispring.sample")`이 @Component 붙은 클래스들만 담긴 Set을 반환하고, 하위 패키지까지 커버하는 테스트 통과.

---

## 4. Day 4 — BeanFactory 구현 + getBean() + JUnit 검증

### 작업 내용
- [ ] `context/BeanFactory.java` 구현:
  ```java
  public class BeanFactory {
      private final Map<Class<?>, Object> beans = new HashMap<>();

      public BeanFactory(String basePackage) {
          Set<Class<?>> classes = new ComponentScanner().scan(basePackage);
          for (Class<?> clazz : classes) {
              beans.put(clazz, clazz.getDeclaredConstructor().newInstance());
          }
      }

      public <T> T getBean(Class<T> type) { ... }
  }
  ```
  (Phase 1은 기본 생성자만 지원. @Autowired 생성자 주입은 Phase 2에서 이 코드를 확장)
- [ ] `getBean(Class<T>)` 구현 시 **타입 매칭 규칙** 결정: 정확한 타입 일치만? 인터페이스로 조회하면 구현체 반환? → 인터페이스 조회 지원 권장 (`type.isAssignableFrom(beanClass)`) — Phase 2에서 DI가 인터페이스 타입으로 주입받으려면 필요
- [ ] 예외 설계: 빈 없음(`NoSuchBeanException`), 같은 타입 2개(`NoUniqueBeanException`) — Spring의 `NoSuchBeanDefinitionException`, `NoUniqueBeanDefinitionException`에 대응
- [ ] JUnit 통합 검증:
  - 같은 타입을 두 번 `getBean()` → **동일 인스턴스**(싱글톤) 확인 (`assertSame`)
  - @Component 없는 클래스 조회 → 예외
  - 인터페이스 타입으로 조회 → 구현체 반환
- [ ] README에 Phase 1 구조·사용법 기록, M1 커밋/태그

### 학습해야 할 개념·원리

| 개념 | 왜 배우는가 |
|------|-------------|
| **IoC(제어의 역전)의 정의** | 객체 생성·연결의 제어권이 개발자 코드(`new`)에서 컨테이너로 넘어간다는 것. Day 4가 끝나면 "내가 new 하지 않았는데 객체가 존재한다"를 직접 만든 코드로 체험하게 됨. 이 시점에서 IoC 개념을 자기 언어로 정리해볼 것. |
| **싱글톤 레지스트리 패턴** | Spring 빈이 싱글톤인 이유(요청마다 생성 비용 절약, 상태 공유). GoF 싱글톤 패턴(private 생성자 + static)과 Spring 방식(컨테이너가 하나만 만들어 Map에 보관)의 차이 — 후자는 클래스 코드를 오염시키지 않는다. |
| **싱글톤 빈과 상태(무상태 설계)** | 싱글톤 빈에 인스턴스 필드로 상태를 두면 왜 위험한지(동시성). Spring 빈을 무상태로 설계하는 관례의 이유. |
| **BeanFactory vs ApplicationContext** | 실제 Spring에서 BeanFactory는 지연 초기화 지원 최소 컨테이너, ApplicationContext는 즉시 초기화+부가기능(이벤트, 국제화 등). 우리 구현은 어느 쪽에 가까운지 비교. |
| **타입 기반 조회와 다형성** | `isAssignableFrom()`의 의미. Spring의 byType 조회가 어떻게 동작하는지의 축소판. |

### 완료 기준 (= M1 마일스톤)
```java
BeanFactory factory = new BeanFactory("com.minispring.sample");
MemberService a = factory.getBean(MemberService.class);
MemberService b = factory.getBean(MemberService.class);
assertSame(a, b);  // 싱글톤 보장
```
위 테스트를 포함한 전체 테스트가 `.\gradlew.bat test`로 통과.

---

## 5. Phase 1 전체 체크리스트 요약

| Day | 산출물 | 핵심 학습 개념 |
|-----|--------|----------------|
| 0 | Gradle 멀티모듈 프로젝트 + git init | Gradle Wrapper, 멀티모듈, 모듈 의존 방향 |
| 1 | 리플렉션 실습 테스트 코드 | Class 객체, 클래스로더, setAccessible, 리플렉션 비용 |
| 2 | @Component 정의 + 샘플 클래스 | @Retention/@Target, "어노테이션은 마커일 뿐" |
| 3 | ComponentScanner | 클래스패스의 실체, 클래스 로딩 vs 초기화, Spring ASM 방식과의 차이 |
| 4 | BeanFactory + getBean() + 테스트 | **IoC**, 싱글톤 레지스트리, BeanFactory vs ApplicationContext |

## 6. Phase 2를 위한 준비 (Phase 1 설계 시 미리 고려)

- BeanFactory의 빈 생성 로직을 **한 메서드로 분리**해두기 → Phase 2에서 "기본 생성자 호출"을 "@Autowired 생성자 + 의존성 재귀 해결"로 교체하기 쉬움
- `Map<Class<?>, Object>` 구조는 Phase 2의 의존성 그래프 해석 시 "생성 중인 빈" 추적용 Set 추가가 필요해짐(순환 의존 탐지) — 지금은 몰라도 되지만 빈 저장 구조를 캡슐화해두면 변경이 국소화됨

## 7. 학습 기록 방식 (권장)

- 매일 작업 후 `docs/learning-log.md`에 **그날 배운 원리 1~3개를 자기 언어로** 기록 (Phase 4의 "실제 Spring과의 비교 분석 문서"의 재료가 됨)
- 실험으로 확인한 것(예: @Retention CLASS로 바꾸면 스캔 실패)은 커밋 메시지나 테스트 코드 주석으로 남기기
- 참고 자료: 김영한 「스프링 핵심 원리 - 기본편」(IoC/DI/싱글톤 컨테이너 개념), 『토비의 스프링』 1장(IoC 등장 배경), Java 공식 Reflection 튜토리얼
