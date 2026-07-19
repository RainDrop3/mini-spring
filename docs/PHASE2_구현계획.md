# Phase 2 구현 계획 — 의존성 주입(DI) + 생명주기

> **프로젝트**: mini-spring (경량 Spring 프레임워크 직접 구현)
> **Phase 2 목표(M2)**: `@Autowired` 생성자 주입으로 의존 관계가 자동 연결되고, 순환 의존을 탐지해 알린다
> **주 목적**: Phase 1과 동일 — 기능 완성보다 "왜 이렇게 동작하는가"의 이해가 우선.

> ⚠️ **이 문서의 결함 기록 (2026-07-20 추가)**
>
> 이 계획서를 처음 작성할 때 **원본 스프린트 계획서(`mini-spring-스프린트-계획서.docx`)를
> 읽지 못한 상태**에서 `PHASE1_구현계획.md`만 근거로 범위를 정했다. 그 결과:
>
> - **누락**: 원본 계획서의 Phase 2는 제목이 "의존성 주입(DI) **+ 생명주기**"이고,
>   7/10 세부 작업에 **"빈 생명주기 콜백(@PostConstruct 형태) 구현 및 테스트"**가 있다.
>   이 항목이 아래 계획에서 통째로 빠졌다. → **8장에서 뒤늦게 보강함**
> - **초과**: 반대로 원본에 없는 `@Primary`/`@Qualifier`, 메타 어노테이션(`@Service`)을
>   범위에 넣었다. 결과적으로 유용했지만 계획된 것은 아니었다.
>
> 교훈: **입력 자료를 읽지 못했으면 그 사실부터 말해야 한다.** 읽을 수 있는 것만 읽고
> 넘어가면 빠진 것을 아무도 모른 채 진행된다.

---

## 0. 출발점과 이번 Phase의 문제의식

Phase 1(M1, tag `M1`)에서 컨테이너는 이만큼 왔다.

```java
BeanFactory factory = new BeanFactory("com.minispring.sample");
MemberService service = factory.getBean(MemberService.class);   // 내가 new 하지 않았다
```

제어권은 넘어갔다(IoC). 그런데 컨테이너는 **기본 생성자만 호출**하고 객체들 사이의 관계는 전혀 모른다.
`MemberService`가 `MemberRepository`를 쓰려면 여전히 내부에서 `new`를 해야 한다 — **IoC는 되었지만 DI는 아직**이다.

Phase 2는 그 마지막 조각을 채운다. 그리고 의존성을 자동으로 잇기 시작하면 **반드시** 두 문제를 만난다.

| 만나게 되는 문제 | 대응 | 다루는 날 |
|------------------|------|-----------|
| A가 B를 필요로 하는데 B가 아직 안 만들어졌다 | 재귀 생성 + 2단계 초기화 | Day 6 |
| A가 B를, B가 다시 A를 필요로 한다 | 순환 탐지 후 예외 | Day 7 |
| 인터페이스로 주입받는데 구현체가 둘이다 | `@Primary` / `@Qualifier` | Day 8 |

세 번째는 Phase 1에서 이미 `NoUniqueBeanException`으로 **미뤄둔 빚**이다. 인터페이스 대상 DI를 하려면 갚아야 한다.

### 0.1 확정 범위

| 항목 | 결정 |
|------|------|
| 핵심 | `@Autowired` **생성자 주입** + 의존성 재귀 해결 |
| 순환 의존 | **탐지 후 예외** (실제 Spring의 생성자 주입과 동일한 동작) |
| 모호성 해소 | `@Primary` / `@Qualifier` + 빈 이름 기반 조회 |
| 메타 어노테이션 | `@Service` / `@Repository` 재귀 해석 |
| 일정 | Day 5~8 (하루 한 주제, 하루 한 커밋) |

> **범위 제한 (일부러 하지 않는 것)**
> - **필드 주입 / setter 주입**: 구현하지 않는다. 다만 Day 7에서 "왜 주입 방식에 따라 순환 의존의 결과가 달라지는가"는 개념으로 정리한다.
> - **3단계 캐시(`singletonFactories`)**: Spring이 필드 주입에서 순환을 푸는 장치. 개념만 언급하고 구현하지 않는다.
> - **`ApplicationContext` 타입 분리**: Phase 1 학습 로그에서 "우리 구현은 이름만 BeanFactory"라고 정리했지만, 타입을 쪼개는 것은 이번 목표(DI)와 무관하므로 미룬다.
> - **스코프(prototype 등), 라이프사이클 콜백(`@PostConstruct`)**: 범위 밖.
>
> 무엇을 안 할지 정하는 것도 설계다. Phase 1의 "JAR 스캔 제외"와 같은 성격의 판단.

---

## 1. Day 5 — `@Autowired` 정의 + 생성자 선택 규칙

### 작업 내용

- [ ] `annotation/Autowired.java` 정의
  ```java
  @Target(ElementType.CONSTRUCTOR)
  @Retention(RetentionPolicy.RUNTIME)
  public @interface Autowired {
      boolean required() default true;   // Spring과 동일한 시그니처 (Phase 2에선 미사용)
  }
  ```
- [ ] `context/ConstructorResolver.java` 구현 — **생성자 선택만** 담당한다
- [ ] 선택 알고리즘 (Spring과 동일하게 맞춘다):
  1. `@Autowired`가 붙은 생성자가 있으면 그것 — **2개 이상이면 예외**
  2. 없고 생성자가 정확히 1개면 그것 (Spring 4.3+ 단일 생성자 암묵 주입)
  3. 없고 여러 개면 기본 생성자, 그마저 없으면 예외
- [ ] JUnit 테스트: 위 세 갈래 + `@Autowired` 2개 부착 시 예외

> **`@Target`을 CONSTRUCTOR로 좁히는 이유**: Spring의 `@Autowired`는 FIELD/METHOD/PARAMETER도 허용하지만, 우리는 생성자 주입만 지원한다. 지원하지 않는 위치를 런타임에 조용히 무시하는 대신 **컴파일 단계에서 막는다**. Phase 1에서 배운 "`@Target`은 제약이다"의 실전 적용.

### 학습해야 할 개념·원리

| 개념 | 왜 배우는가 |
|------|-------------|
| **생성자가 1개면 `@Autowired`를 생략해도 되는 이유** | Spring 4.3부터의 동작. "특별 대우"가 아니라 **선택의 여지가 없어 모호하지 않기 때문**이다. 규칙 2번을 직접 구현하면 이게 문법적 편의가 아니라 논리적 귀결임을 알게 된다. |
| **왜 생성자 주입을 권장하는가** | ① 필수 의존성을 타입 시스템이 강제한다(누락 시 컴파일/기동 실패) ② 필드를 `final`로 둘 수 있어 불변 ③ 컨테이너 없이 `new`로 테스트 가능 ④ 순환 의존이 **기동 시점에** 드러난다(Day 7과 연결). |
| **`Constructor<?>`와 `getParameterTypes()`** | 리플렉션으로 "이 객체를 만들려면 무엇이 필요한가"를 읽어내는 방법. Day 6 재귀 해결의 입력이 된다. |
| **책임 분리** | 생성자 "선택"과 의존성 "해결"은 다른 관심사다. `ConstructorResolver`로 떼어두면 Day 8에서 해소 규칙이 복잡해져도 이 클래스는 안 바뀐다. |

### 완료 기준
`@Autowired` 유무·생성자 개수에 따라 올바른 생성자가 선택되고, 모호한 경우(`@Autowired` 2개)에 예외가 나는 테스트 통과. 아직 주입은 하지 않는다.

---

## 2. Day 6 — 의존성 재귀 해결 (2단계 초기화)

Phase 2에서 **구조가 가장 크게 바뀌는 날**.

### 작업 내용

현재 `BeanFactory` 생성자는 스캔 결과를 순회하며 **즉시** 빈을 만든다.

```java
// Phase 1 (BeanFactory.java)
for (Class<?> componentClass : componentClasses) {
    registry.register(componentClass, createBean(componentClass));
}
```

A를 만드는데 B가 필요한 순간 이 구조는 무너진다. B가 아직 순회 차례가 아닐 수 있기 때문이다.
그래서 **"어떤 빈이 존재할 예정인지"를 먼저 전부 등록**해두어야 한다.

```
[Phase 1]  스캔 → 순회하며 즉시 생성 → Map에 등록
[Phase 2]  스캔 → BeanDefinition 등록(1단계) → 각 정의를 생성(2단계, 재귀)
```

- [ ] `context/BeanDefinition.java` — `beanClass`, `beanName`, `primary`를 담는 값 객체
- [ ] `context/BeanDefinitionRegistry.java` — 정의 보관 + **타입 후보 탐색**
  - Phase 1의 `SingletonRegistry.findCandidates()`가 하던 일이 여기로 이관된다.
    인스턴스가 아니라 **정의**를 기준으로 찾아야 아직 생성되지 않은 빈도 후보가 되기 때문.
  - **"정확 일치 우선" tie-break 규칙은 정의 레벨에서 그대로 유지한다.**
- [ ] `BeanFactory.createBean()` 확장 — 선택된 생성자의 파라미터 타입마다 `resolveDependency()` 재귀 호출
- [ ] `SingletonRegistry`는 **완성된 싱글톤 캐시** 역할만 남긴다
- [ ] 샘플 확장: `MemberService`가 `MemberRepository`를 생성자로 주입받도록 수정
- [ ] JUnit 테스트:
  - 주입된 의존성이 컨테이너의 그 싱글톤과 **동일 인스턴스**(`assertSame`)
  - 3단계 이상 깊은 의존 체인(A → B → C)
  - **공유 의존성**(A → C, B → C)이 한 번만 생성되는지 — 재귀의 종료 조건 검증
  - 없는 타입을 주입받으려 하면 기동 시점에 실패

> **재귀의 종료 조건**은 "이미 생성된 싱글톤이 캐시에 있으면 그대로 반환"이다. 이게 없으면 공유 의존성이 두 번 생성되어 **싱글톤이 조용히 깨진다**. 눈에 잘 안 띄는 버그이므로 반드시 테스트로 고정할 것.

### 학습해야 할 개념·원리

| 개념 | 왜 배우는가 |
|------|-------------|
| **BeanDefinition = "빈의 설계도"** | Spring의 핵심 추상화. 컨테이너는 객체를 바로 만들지 않고 **정의를 먼저 모은다**. XML·자바 설정·어노테이션 등 출처가 달라도 전부 BeanDefinition으로 정규화되기 때문에 한 컨테이너가 여러 설정 방식을 지원할 수 있다. |
| **왜 2단계로 나눠야 하는가** | 정의 등록과 인스턴스 생성을 분리하지 않으면 순서 의존성이 생긴다. "선언은 순서와 무관하게, 생성은 필요한 순서대로" — 이것이 DI 컨테이너의 기본 골격. |
| **의존성 해결은 그래프 순회다** | 빈들은 의존 관계로 방향 그래프를 이룬다. 재귀 생성은 곧 DFS이고, 싱글톤 캐시는 방문 표시(memoization)다. Day 7의 순환 탐지는 이 DFS에 **현재 경로 스택**을 더한 것에 불과하다. |
| **캐시가 곧 싱글톤 보장** | Phase 1에서 "싱글톤은 컨테이너가 Map에 캐싱하기 때문"이라고 정리한 것이 여기서 검증된다. 캐시 조회를 빠뜨리는 순간 싱글톤이 깨진다. |

### 완료 기준
```java
BeanFactory factory = new BeanFactory("com.minispring.sample");
MemberService service = factory.getBean(MemberService.class);
assertSame(factory.getBean(MemberRepository.class), service.getRepository());
```
주입된 객체가 컨테이너의 싱글톤과 같고, Phase 1 테스트도 전부 통과한다.

---

## 3. Day 7 — 순환 의존 탐지

### 작업 내용

- [ ] `SingletonRegistry`에 `LinkedHashSet<Class<?>> beansInCreation` 추가
- [ ] 생성 진입 시 등록 → 이미 있으면 `CircularDependencyException`
- [ ] `context/CircularDependencyException.java` — 메시지에 **순환 경로**를 담는다 (`A → B → C → A`)
- [ ] 생성 성공/실패 어느 쪽이든 추적에서 제거되도록 **`try-finally`**
- [ ] JUnit 테스트: 2개 순환(A ↔ B), 3개 순환(A → B → C → A), **자기 자신 참조**(A → A), 예외 메시지의 경로 검증
- [ ] 정상 케이스가 망가지지 않았는지 회귀 확인 (공유 의존성은 순환이 아니다!)

> **`LinkedHashSet`을 쓰는 이유**: 단순 `HashSet`이면 "순환이 있다"까지만 말할 수 있다. 삽입 순서가 유지되어야 **어디서 어디로 도는지** 경로를 그려 보여줄 수 있다. 에러 메시지의 품질이 곧 프레임워크의 품질이다.

> **Phase 1의 예측 검증**: Phase 1 계획서 6장에서 "빈 저장 구조를 캡슐화해두면 순환 의존 탐지 추가 시 변경이 국소화된다"고 적었다. 실제로 `SingletonRegistry`와 `createBean()` 안에서 변경이 끝나는지 확인하고, **맞았는지 틀렸는지를 학습 로그에 남길 것.** 설계 판단을 사후 검증하는 연습.

### 학습해야 할 개념·원리

| 개념 | 왜 배우는가 |
|------|-------------|
| **생성자 주입은 순환을 원리적으로 풀 수 없다** | 생성자가 끝나야 객체가 존재하는데, A는 B의 완성을, B는 A의 완성을 기다린다. 닭-달걀 문제라 어떤 영리한 구현으로도 해결되지 않는다. **"안 만든 게 아니라 못 만드는 것"**을 이해하는 게 핵심. |
| **필드/setter 주입은 왜 풀리는가** | 객체를 **먼저 만들고** 나중에 채우므로, 미완성 객체의 참조를 먼저 넘겨줄 수 있다. Spring은 이를 위해 3단계 캐시(`singletonObjects` / `earlySingletonObjects` / `singletonFactories`)를 둔다. 구현하지 않되 **주입 방식이 순환 가능 여부를 결정한다**는 사실을 이해할 것. |
| **그럼에도 생성자 주입이 권장되는 이유** | 순환을 "못 푸는 것"이 오히려 장점이다. 필드 주입은 순환을 **조용히 삼켜서** 설계 문제를 감춘다. 기동 시점에 터지는 편이 낫다. Spring Boot 2.6부터 순환 의존이 기본 금지된 것도 같은 판단. |
| **순환 의존은 버그가 아니라 설계 신호** | 탐지해서 우회할 대상이 아니라 **책임 분리를 다시 보라는 신호**다. 보통 두 클래스가 실제로는 하나의 책임을 나눠 갖고 있거나, 제3의 협력자가 빠져 있다. |
| **DFS의 방문 표시 vs 재귀 스택** | "이미 생성 완료"(싱글톤 캐시)와 "지금 생성 중"(`beansInCreation`)은 **다른 상태**다. 이 둘을 구분하지 못하면 공유 의존성(A→C, B→C)을 순환으로 오탐한다. 그래프 알고리즘의 흰색/회색/검은색 표시와 정확히 같은 구조. |

### 완료 기준
`A ↔ B` 순환 픽스처로 컨테이너를 띄우면 `CircularDependencyException`이 발생하고, 메시지에 순환 경로가 담긴다. 공유 의존성은 오탐하지 않는다.

---

## 4. Day 8 — `@Primary` / `@Qualifier` + 메타 어노테이션 (= M2)

Phase 1에서 미뤄둔 빚을 갚는 날.

### 4.1 빈 이름 도입

Phase 1에서 `Component.value()`를 **정의만 해두고 쓰지 않았다.** 이름으로 구현체를 지목하려면 이제 필요하다.

- [ ] 이름 유도: `@Component("...")`에 값이 있으면 그것, 없으면 클래스 simpleName의 첫 글자를 소문자로
- [ ] `getBean(String name, Class<T> type)` 오버로드 추가
- [ ] **실험**: Spring의 실제 규칙(`Introspector.decapitalize`)은 **첫 두 글자가 모두 대문자면 그대로 둔다**
  (`MemberService` → `memberService`, 하지만 `URLParser` → `URLParser`). 왜 이런 예외가 있는지 생각해보고 테스트로 남길 것.

### 4.2 후보 해소 순서

Day 6에서 만든 타입 후보 탐색 **뒤에** 붙는다.

1. 후보가 1개 → 확정
2. `@Qualifier`가 있으면 **빈 이름**으로 필터
3. `@Primary`가 정확히 하나면 그것 (둘 이상이면 예외)
4. 그래도 남으면 `NoUniqueBeanException`

- [ ] `annotation/Qualifier.java` (`@Target({CONSTRUCTOR, PARAMETER})`), `annotation/Primary.java`
- [ ] `BeanDefinition.primary` 플래그 채우기
- [ ] JUnit 테스트: 구현체 2개 상황에서 `@Primary`로 해소 / `@Qualifier`로 해소 / `@Primary` 2개면 예외 / 아무 것도 없으면 `NoUniqueBeanException`

> **선택 과제**: Spring은 3과 4 사이에 "**파라미터 이름**과 빈 이름 일치" 단계가 하나 더 있다. 구현하려면 `build.gradle.kts`에 `-parameters` 컴파일 옵션이 필요하다 — 없으면 파라미터명이 `arg0`으로 지워진다. 여유가 있으면 넣고, 아니면 **왜 Spring이 `-parameters`를 요구하는지**만 이해하고 넘어간다. (컴파일러가 기본적으로 파라미터 이름을 버린다는 사실 자체가 학습 포인트)

### 4.3 메타 어노테이션

- [ ] `annotation/Service.java`, `annotation/Repository.java` — 각각 `@Component`를 붙여 정의
- [ ] `ComponentScanner.isComponent()`의 `isAnnotationPresent(Component.class)` 단순 검사를 **재귀 탐색**으로 교체
- [ ] `visited` Set으로 어노테이션 사이의 순환 방지, `java.lang.annotation.*` 패키지는 건너뛰기
- [ ] 회귀 확인: `@Component`가 붙은 **어노테이션 타입 자체**는 계속 빈이 되면 안 된다 (`isAnnotation()` 검사 유지)

> **먼저 터뜨려볼 것**: `visited` 없이 순진하게 재귀를 짜면 `StackOverflowError`가 난다. 어노테이션에는 `@Retention`, `@Target`, `@Documented` 같은 메타 어노테이션이 다시 붙어 있고 이들이 서로를 참조하기 때문이다. **한 번 터뜨려본 다음 방어하는 순서**로 진행하면 왜 방어가 필요한지 몸으로 안다.

### 4.4 마무리

- [ ] `README.md` 진행 현황·사용법 갱신 (조회 규칙 표에 `@Primary`/`@Qualifier` 추가)
- [ ] `docs/learning-log.md`에 Day 5~8 기록
- [ ] 커밋 후 **`M2` 태그**

### 학습해야 할 개념·원리

| 개념 | 왜 배우는가 |
|------|-------------|
| **타입만으로는 부족한 순간이 온다** | Phase 1의 `NoUniqueBeanException`은 설계 미비가 아니라 **타입 기반 DI의 본질적 한계**였다. 자바의 타입 시스템은 "MemberRepository 구현체"까지만 구분하지 "그 중 어느 것"은 표현하지 못한다. `@Qualifier`는 타입 위에 **이름이라는 두 번째 좌표축**을 얹는 장치. |
| **`@Primary`와 `@Qualifier`의 역할 차이** | `@Primary`는 **제공자**가 정하는 기본값(선언 지점 1곳), `@Qualifier`는 **소비자**가 지목하는 선택(사용 지점마다). 그래서 `@Qualifier`가 `@Primary`를 이긴다 — 더 구체적인 의사표시이기 때문. 해소 순서가 이 우선순위를 코드로 표현한다. |
| **메타 어노테이션과 합성** | `@Service`는 기능이 없다. 그저 `@Component`를 달고 있을 뿐이고, 스캐너가 재귀적으로 그것을 발견한다. **어노테이션은 마커일 뿐**이라는 Day 2의 관점이 한 겹 더 확장된 것. `@SpringBootApplication`이 여러 어노테이션의 합성인 것도 같은 원리. |
| **어노테이션 그래프의 순환** | 메타 어노테이션은 방향 그래프이고 순환이 실재한다. Day 7의 빈 순환 탐지와 **완전히 같은 문제**를 다른 도메인에서 다시 만난다 — 하루 만에 같은 패턴을 두 번 쓰게 되는 경험. |

### 완료 기준 (= M2 마일스톤)
```java
BeanFactory factory = new BeanFactory("com.minispring.sample");

// 1) 생성자 주입 — 컨테이너의 싱글톤이 그대로 주입된다
MemberService service = factory.getBean(MemberService.class);
assertSame(factory.getBean(MemberRepository.class), service.getRepository());

// 2) 구현체가 둘이어도 @Primary/@Qualifier로 해소된다
// 3) 순환 의존은 기동 시점에 CircularDependencyException
// 4) @Service 붙은 클래스도 스캔된다
```
전체 테스트가 `.\gradlew.bat test`로 통과.

---

## 5. Phase 2 전체 체크리스트 요약

| Day | 산출물 | 핵심 학습 개념 |
|-----|--------|----------------|
| 5 | `@Autowired`, `ConstructorResolver` | 생성자 선택 규칙, 생성자 주입을 권장하는 이유 |
| 6 | `BeanDefinition`, `BeanDefinitionRegistry`, 재귀 주입 | **DI**, 2단계 초기화, 의존성 그래프 DFS |
| 7 | `CircularDependencyException`, 생성 중 추적 | 순환을 못 푸는 이유, 주입 방식과 순환의 관계, 3단계 캐시(개념) |
| 8 | `@Primary`, `@Qualifier`, `@Service`/`@Repository` | 타입 기반 DI의 한계, 제공자 vs 소비자 우선순위, 메타 어노테이션 |

---

## 6. 기존 테스트에 생기는 변화 (미리 인지할 것)

Phase 2는 Phase 1 테스트 하나를 **의도적으로 깨뜨린다.**

- **`BeanFactoryTest.기본_생성자가_없으면_기동에_실패한다`** (픽스처 `NeedsArgument(String required)`)
  - Phase 1: 기본 생성자가 없어서 → `BeansException("기본 생성자가 없어...")`
  - Phase 2: **생성자가 1개뿐이므로 자동 주입 대상**이 되고 → `String` 타입 빈이 없어 **주입 실패** 예외로 바뀐다
  - → "주입할 수 없는 의존성" 케이스로 의미를 재정의해 수정한다. **버그가 아니라 동작이 바뀐 것**임을 커밋 메시지에 남길 것.

나머지 Phase 1 테스트(싱글톤 보장, 인터페이스 조회, 스캔 필터링 등)는 **전부 그대로 통과해야 한다**. 이것이 리팩터링의 안전망이다.

---

## 7. Phase 3을 위한 준비 (Phase 2 설계 시 미리 고려)

- `BeanFactory`가 커진다. Phase 3에서 `ApplicationContext`를 얹을 때 **"빈을 만들고 조회한다"는 책임만 남기고** 나머지를 밖으로 뺄 수 있도록, 스캔 트리거·정의 등록·인스턴스 생성의 경계를 흐리지 말 것.
- Phase 3의 `@Controller`는 `@Component`를 메타 어노테이션으로 갖는 형태가 된다 — Day 8의 재귀 탐색이 그대로 재사용된다.
- 핸들러 매핑에서 "특정 어노테이션이 붙은 빈 전부"를 찾을 일이 생긴다. `getBeansWithAnnotation(Class<? extends Annotation>)` 같은 조회가 필요해질 것 — Phase 2에서 만들 필요는 없지만, 빈 목록 순회가 가능한 구조는 유지해둘 것.

---

## 8. 학습 기록 방식

Phase 1과 동일하게 `docs/learning-log.md`에 그날 배운 원리를 자기 언어로 남긴다.
특히 Phase 2는 **예측을 사후 검증할 거리**가 두 개 있으니 놓치지 말 것:

1. Phase 1에서 "`createBean()`을 한 메서드로 고립시켜두면 Phase 2 확장이 쉽다"고 예측했다 → 실제로 그랬는가?
2. Phase 1에서 "`SingletonRegistry`로 캡슐화해두면 순환 탐지 추가가 국소적이다"라고 예측했다 → 실제로 그랬는가?

맞았으면 왜 맞았는지, 틀렸으면 무엇을 놓쳤는지 적는 것이 Phase 4 비교 분석 문서의 좋은 재료가 된다.

---

## 8. (뒤늦게 보강) 빈 생명주기 콜백 — `@PostConstruct`

> 원본 스프린트 계획서 Phase 2 / 7/10(금) 항목. 위 계획에서 누락되어 Phase 4 종료 후 보강했다.

### 작업 내용

- [x] `annotation/PostConstruct.java` — `@Target(METHOD)`, `@Retention(RUNTIME)`
- [x] `context/InitCallbackResolver.java` — 콜백 탐색 (생성자 선택을 `ConstructorResolver`로
      떼어낸 것과 같은 이유로 분리)
- [x] `BeanFactory.getOrCreate()`를 3단계로: **인스턴스화 → 초기화 콜백 → 캐시 등록**
- [x] 규칙: 파라미터 없어야 함 / 한 클래스에 하나 / static 불가 / **부모 콜백이 먼저**
- [x] `BeanInitializationException` — 생성 실패와 구분한다
- [x] 테스트 11개

### 학습해야 할 개념·원리

| 개념 | 왜 배우는가 |
|------|-------------|
| **"만들기"와 "준비하기"의 분리** | 생성자는 객체를 만드는 자리다. 캐시 예열·커넥션 검증 같은 무거운 초기화를 넣으면 객체 생성과 부수효과가 뒤섞이고, 테스트에서 `new` 하기만 해도 그 일이 벌어진다. |
| **확장점은 단계를 쪼개야 생긴다** | Phase 4 Day 14에서 Spring의 `doCreateBean`을 읽고 "우리는 생성이 곧 완성이라 `@PostConstruct`를 넣을 **시점이 없다**"고 분석했다. 그 분석대로 단계를 하나 늘리자 자리가 생겼다 — **분석이 곧 설계였다.** |
| **부모 콜백이 먼저인 이유** | 생성자 호출 순서와 같은 논리. 부모가 준비되지 않은 상태에서 자식 초기화가 돌면 안 된다. 자식이 오버라이드했다면 두 번 부르지 않는다. |
| **초기화 실패와 생성 실패의 구분** | "객체를 못 만들었다"와 "만들었는데 준비에 실패했다"는 원인을 찾을 자리가 다르다(생성자·의존성 vs 콜백 본문). 예외 타입을 나눈 이유. |
| **실제 Spring과의 차이** | Spring은 JSR-250의 `jakarta.annotation.PostConstruct`를 `CommonAnnotationBeanPostProcessor`가 처리한다. 즉 **`BeanPostProcessor`의 한 사례**일 뿐이다. 우리는 그 확장 구조 없이 `BeanFactory`에 직접 박아 넣었다 — 기능은 같고 확장성은 다르다. |

### 완료 기준
```java
@Service
class Warmer {
    private final DataSource dataSource;
    private List<String> cache;

    Warmer(DataSource dataSource) { this.dataSource = dataSource; }

    @PostConstruct
    void warmUp() { cache = dataSource.loadAll(); }   // 주입 완료 후 실행됨
}
```
의존성이 채워진 뒤 콜백이 실행되고, 싱글톤이므로 한 번만 호출된다.
