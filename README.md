# mini-spring

Spring의 내부 동작 원리를 이해하기 위해 경량 Spring 프레임워크를 **순수 JDK만으로** 직접 구현하는 학습 프로젝트.

> 제약: 본체 코드에는 어떤 외부 라이브러리도 쓰지 않는다(Spring이 내부적으로 쓰는 ASM, classgraph 포함).
> 의존성은 테스트용 JUnit 5뿐이다.

## 진행 현황

| Phase | 마일스톤 | 상태 |
|-------|----------|------|
| Phase 1 | **M1** — `@Component` 스캔 → 싱글톤 등록 → `getBean()` 조회 | ✅ 완료 |
| Phase 2 | **M2** — `@Autowired` 생성자 주입, 순환 의존 탐지, `@Primary`/`@Qualifier` | ✅ 완료 |
| Phase 3 | M3 — `@Controller` / 디스패처 서블릿 | 예정 |

## 모듈 구조

```
mini-spring/
├── mini-spring-core/          # IoC 컨테이너, 어노테이션, DI
│   └── src/main/java/com/minispring/
│       ├── annotation/        # @Component, @Autowired, @Primary, @Qualifier,
│       │                      #   @Service, @Repository, AnnotationUtils
│       ├── scanner/           # ComponentScanner
│       └── context/           # BeanFactory, BeanDefinition(+Registry),
│                              #   SingletonRegistry, ConstructorResolver, 예외
└── mini-spring-web/           # Phase 3에서 추가 예정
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

// 2. 패키지를 지정해 컨테이너를 띄운다 (스캔 + 빈 생성 + 의존성 연결이 이 시점에 모두 끝난다)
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

빈 이름은 `@Component("...")`의 값이거나, 없으면 클래스 이름의 첫 글자를 소문자로 바꾼 것이다
(`MemberService` → `memberService`). 단 **앞 두 글자가 대문자면 그대로 둔다** (`URLParser` → `URLParser`).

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
└── CircularDependencyException      순환 의존 (경로를 메시지에 포함)
```

전부 런타임 예외다 — 빈 조회·생성 실패는 대개 복구 불가능한 설정 실수라
호출부에 try-catch를 강요할 이유가 없기 때문. Spring의 예외 계층도 같은 판단을 따른다.

## 동작 원리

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

## 빌드 / 테스트

```powershell
.\gradlew.bat test     # 전체 테스트
.\gradlew.bat build
```

Gradle Wrapper를 포함하므로 Gradle 전역 설치는 필요 없다. JDK 21 필요.

## 문서

- [Phase 1 구현 계획](docs/PHASE1_구현계획.md)
- [Phase 2 구현 계획](docs/PHASE2_구현계획.md)
- [학습 로그](docs/learning-log.md)
