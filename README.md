# mini-spring

Spring의 내부 동작 원리를 이해하기 위해 경량 Spring 프레임워크를 **순수 JDK만으로** 직접 구현하는 학습 프로젝트.

> 제약: 본체 코드에는 어떤 외부 라이브러리도 쓰지 않는다(Spring이 내부적으로 쓰는 ASM, classgraph 포함).
> 의존성은 테스트용 JUnit 5뿐이다.

## 진행 현황

| Phase | 마일스톤 | 상태 |
|-------|----------|------|
| Phase 1 | **M1** — `@Component` 스캔 → 싱글톤 등록 → `getBean()` 조회 | ✅ 완료 |
| Phase 2 | M2 — `@Autowired` 생성자 주입, 순환 의존 탐지 | 예정 |
| Phase 3 | M3 — `@Controller` / 디스패처 서블릿 | 예정 |

## 모듈 구조

```
mini-spring/
├── mini-spring-core/          # IoC 컨테이너, 어노테이션, DI
│   └── src/main/java/com/minispring/
│       ├── annotation/        # @Component
│       ├── scanner/           # ComponentScanner
│       └── context/           # BeanFactory, SingletonRegistry, 예외
└── mini-spring-web/           # Phase 3에서 추가 예정
```

모듈을 나눈 이유는 의존 방향을 빌드 도구가 강제하게 하기 위함이다 — `web → core`는 가능하지만
`core → web`은 불가능하다. 실제 Spring의 spring-core / spring-context / spring-web 분리와 같은 발상.

## Phase 1 사용법

```java
// 1. 빈으로 관리할 클래스에 @Component를 붙인다
@Component
public class MemberService {
    public String hello() { return "hello"; }
}

// 2. 패키지를 지정해 컨테이너를 띄운다 (스캔 + 빈 생성이 이 시점에 모두 끝난다)
BeanFactory factory = new BeanFactory("com.minispring.sample");

// 3. 타입으로 조회한다 — 몇 번을 조회해도 같은 인스턴스
MemberService a = factory.getBean(MemberService.class);
MemberService b = factory.getBean(MemberService.class);
assert a == b;

// 인터페이스 타입으로 조회하면 대입 가능한 구현체가 온다
MemberRepository repo = factory.getBean(MemberRepository.class); // → MemoryMemberRepository
```

### 조회 규칙

| 상황 | 결과 |
|------|------|
| 정확히 일치하는 타입의 빈이 있음 | 그 빈 (하위 타입이 더 있어도 모호해지지 않음) |
| 대입 가능한 빈이 정확히 하나 | 그 빈 |
| 대입 가능한 빈이 없음 | `NoSuchBeanException` |
| 대입 가능한 빈이 둘 이상 | `NoUniqueBeanException` |

Spring의 `NoSuchBeanDefinitionException` / `NoUniqueBeanDefinitionException`에 대응한다.
모두 `BeansException`(런타임 예외)의 하위 타입 — 빈 조회 실패는 대개 복구 불가능한 설정 실수라
호출부에 try-catch를 강요할 이유가 없기 때문이다.

## 동작 원리 (Phase 1)

```
BeanFactory("com.minispring.sample")
  │
  ├─ ComponentScanner.scan()
  │    ├─ "com.minispring.sample" → "com/minispring/sample"
  │    ├─ ClassLoader.getResources(path)  ← 복수 URL (main/test 출력 디렉토리 등)
  │    ├─ 디렉토리 재귀 순회로 .class 수집
  │    ├─ 파일 경로 → FQCN → Class.forName(name, false, loader)   ← 초기화는 지연
  │    └─ @Component 필터 + 인스턴스화 불가 타입(인터페이스/추상/어노테이션) 제외
  │
  └─ 각 클래스마다 기본 생성자 호출 → SingletonRegistry(Map)에 보관
```

## 알려진 범위 제한 (의도적)

- **JAR 내부 스캔 미지원.** 파일시스템 디렉토리만 훑는다. 원리는 동일하고 `JarFile` 순회로 바뀔 뿐이다.
- **`Class.forName`으로 후보 클래스를 전부 로드한다.** 실제 Spring은 ASM으로 바이트코드 메타데이터만
  읽어 불필요한 클래스 로딩을 피한다. 여기서는 `initialize=false`로 static 초기화만 지연시키는 선에서 타협했다.
- **메타 어노테이션 미해석.** `@Service`/`@Repository`처럼 `@Component`를 메타 어노테이션으로 갖는 구조는
  Phase 1 범위 밖이다.
- **의존성 주입 없음.** 기본 생성자만 호출한다. Phase 2에서 `BeanFactory.createBean()` 한 곳만 확장한다.

## 빌드 / 테스트

```powershell
.\gradlew.bat test     # 전체 테스트
.\gradlew.bat build
```

Gradle Wrapper를 포함하므로 Gradle 전역 설치는 필요 없다. JDK 21 필요.

## 문서

- [Phase 1 구현 계획](docs/PHASE1_구현계획.md)
- [학습 로그](docs/learning-log.md)
