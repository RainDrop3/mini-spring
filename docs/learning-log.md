# 학습 로그

> 그날 배운 원리를 자기 언어로 기록. Phase 4의 "실제 Spring과의 비교 분석 문서" 재료.

---

## Day 1 — 리플렉션 API

**1. `Class` 객체는 JVM 안에 클래스당 하나뿐이다.**
`Foo.class`, `instance.getClass()`, `Class.forName("Foo")` 셋이 `assertSame`으로 통과한다.
클래스를 로드할 때 JVM이 메타데이터를 `Class` 객체로 만들어 보관하고, 리플렉션은 그걸 읽는 API일 뿐이다.
(정확히는 "클래스로더당 하나" — 같은 클래스라도 다른 로더가 로드하면 다른 `Class` 객체가 된다.)

**2. 컨테이너는 항상 `getDeclared*` 계열을 쓴다.**
`getFields()`는 상속 포함 public만, `getDeclaredFields()`는 그 클래스에 선언된 전부.
private 필드에 주입해야 하는 컨테이너 입장에서 전자는 쓸모가 없다.

**3. 싱글톤은 JVM이 주는 게 아니다.**
`newInstance()`는 호출할 때마다 새 객체를 만든다. "빈이 싱글톤"인 것은 순전히
컨테이너가 만든 객체를 Map에 캐싱하기 때문 — Day 4에서 실제로 그렇게 구현했다.

**4. 로딩과 초기화는 다른 단계다.**
`Class.forName(name, false, loader)`는 로드만 하고 static 블록을 실행하지 않는다.
실험하다 한 번 틀렸다: 프로브 클래스의 static 필드를 읽어서 플래그를 확인하려 했는데,
**그 읽기 자체가 초기화를 트리거**해서 관찰이 불가능했다. 플래그를 다른 클래스로 빼서 해결.
관찰 행위가 관찰 대상을 바꿔버린 셈.

---

## Day 2 — @Component 어노테이션

**1. 어노테이션은 아무 동작도 하지 않는다.**
`@Component`의 본문은 `String value() default "";` 한 줄이 전부다.
"컴포넌트를 자동 등록해주는 기능"은 어노테이션에 없고, 그걸 **읽는 쪽**(스캐너)이 만든다.
Spring을 "마법"으로 느끼게 만드는 착시의 정체가 이거였다.

**2. `@Retention`이 RUNTIME이 아니면 컨테이너는 존재조차 알 수 없다. (실험으로 확인)**
`@Component`와 모든 게 같고 `RetentionPolicy.CLASS`만 다른 `@ClassRetained`를 만들어 붙여보니
`isAnnotationPresent()`가 `false`, `getDeclaredAnnotations()`도 길이 0.
클래스 파일에는 `RuntimeInvisibleAnnotations`로 분명히 기록되어 있는데도 JVM이 런타임에 노출하지 않는다.
Spring의 모든 어노테이션이 RUNTIME인 이유.

**3. `@Target(TYPE)`에는 어노테이션 선언도 포함된다.**
그래서 `@Component`를 어노테이션 위에 붙이는 게 문법적으로 가능하고,
그게 바로 `@Service`/`@Repository`의 메타 어노테이션 구조다.
Phase 1은 해석하지 않으므로 이런 타입은 빈에서 제외하도록 명시적으로 걸렀다.

---

## Day 3 — 컴포넌트 스캔

**1. "클래스패스"의 실체를 눈으로 봤다.**
`ClassLoader.getResources("com/minispring/sample")`가 돌려주는 건 URL의 **Enumeration** — 복수다.
Gradle 테스트 실행에서는 main 출력 디렉토리와 test 출력 디렉토리가 각각 잡힌다.
클래스패스란 결국 클래스로더가 뒤지는 디렉토리 목록이고, 같은 패키지가 여러 물리 위치에
흩어져 있을 수 있다는 게 코드로 확인됐다. `if`가 아니라 `for`로 처리해야 하는 이유.

**2. 한글 경로에서 스캔이 조용히 실패한다. (Windows 함정)**
URL의 path는 퍼센트 인코딩되어 있다 — `계절학기` → `%EA%B3%84%EC%A0%88%ED%95%99%EA%B8%B0`.
디코딩 없이 `new File(...)`에 넘기면 예외가 아니라 `listFiles()`가 `null`을 반환하고,
결과가 **빈 Set**이 된다. 예외로 터지지 않는 실패가 제일 무섭다.
`URLDecoder.decode(path, UTF_8)`로 해결하고 테스트로 고정해뒀다.

**3. 스캔 단계에서 클래스를 초기화하면 안 된다.**
`Class.forName(fqcn)`(initialize 기본값 true)를 쓰면 스캔만 했을 뿐인데
후보에도 못 든 클래스의 static 블록까지 전부 실행된다. DB 커넥션을 여는 static 초기화가
있었다면? `initialize=false`로 막고, static 블록을 가진 `EagerComponent`로 테스트해서 증명했다.
실제 Spring은 여기서 한 발 더 나가 ASM으로 바이트코드만 읽는다 — **아예 로드조차 하지 않는다.**
우리 구현과 Spring의 가장 큰 격차가 이 지점.

**4. 어노테이션이 붙었다고 다 빈이 되는 건 아니다.**
인터페이스·추상 클래스·어노테이션 타입·non-static 내부 클래스는 인스턴스화가 불가능하다.
스캐너에서 걸러야 BeanFactory가 `InstantiationException`으로 터지지 않는다.
"어디서 거를 것인가"도 설계 판단이었다 — 생성 시점보다 스캔 시점이 낫다고 봤다.

---

## Day 4 — BeanFactory (M1 달성)

**1. IoC를 내 손으로 만들고 나서야 정의가 와닿았다.**
`new MemberService()`를 어디에도 쓰지 않았는데 `getBean(MemberService.class)`가 객체를 준다.
바뀐 건 "누가 객체를 만드는가"가 아니라 **"언제 어떻게 만들지를 누가 결정하는가"**다.
사용하는 쪽은 "무엇이 필요한지"만 말한다. 제어권이 넘어갔다는 게 이 뜻.

**2. 싱글톤 레지스트리 vs GoF 싱글톤.**
GoF 방식은 클래스에 private 생성자 + static getInstance를 박아야 한다 — 클래스 코드가 오염되고,
테스트에서 갈아끼울 수도 없다. 컨테이너 방식은 평범한 클래스를 하나만 만들어 Map에 담을 뿐이다.
그래서 빈 클래스는 테스트에서 그냥 `new` 할 수 있다.
그리고 싱글톤의 범위는 JVM 전역이 아니라 **컨테이너 하나**다 — 컨테이너를 두 개 만들면 빈도 둘.
테스트로 확인(`싱글톤의_범위는_컨테이너다`).

**3. 싱글톤이니까 무상태여야 한다.**
하나의 인스턴스를 모든 요청이 공유한다. 인스턴스 필드에 요청별 상태를 두면 그대로 동시성 버그다.
Spring 빈을 무상태로 설계하는 관례가 "스타일"이 아니라 구조적 필연이라는 걸 알겠다.

**4. `isAssignableFrom()`이 다형 조회의 전부.**
`type.isAssignableFrom(beanType)` 한 줄로 인터페이스 조회가 된다.
다만 후보가 2개면 고를 수 없어 `NoUniqueBeanException`. Spring이 `@Primary`/`@Qualifier`를
왜 필요로 하는지가 여기서 자연스럽게 나온다 — 타입만으로는 부족한 순간이 반드시 온다.
정확히 일치하는 타입을 먼저 보게 한 것도 같은 맥락의 tie-break 규칙.

**5. 우리 구현은 BeanFactory보다 ApplicationContext에 가깝다.**
이름은 BeanFactory지만 생성자에서 스캔과 빈 생성을 전부 끝낸다(즉시 초기화).
실제 Spring의 BeanFactory는 지연 초기화 지원 최소 컨테이너고, 즉시 초기화 + 부가 기능은
ApplicationContext 쪽이다. 즉시 초기화의 이점은 **설정 오류가 기동 시점에 드러난다**는 것 —
기본 생성자가 없는 클래스는 `getBean` 호출 때가 아니라 컨테이너를 띄우는 순간 터진다.

**6. Phase 2를 위해 남겨둔 이음매.**
- 빈 생성을 `createBean(Class)` 한 메서드로 고립시켰다 → 여기만 "@Autowired 생성자 선택 +
  의존성 재귀 해결"로 바꾸면 된다.
- 빈 저장을 `SingletonRegistry`로 캡슐화했다 → 순환 의존 탐지용 "생성 중인 빈" Set이
  추가돼도 변경이 그 클래스 안에서 끝난다.
