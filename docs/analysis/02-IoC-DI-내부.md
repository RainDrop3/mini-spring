# 02 — IoC/DI 내부 대조: mini-spring vs Spring Framework

> **대조 대상**: `spring-framework` **태그 `v6.2.1`** (예제 앱이 실제로 쓰는 버전)
> **인용 형식**: `모듈/경로/파일:줄번호` — 태그를 고정했으므로 그대로 찾아갈 수 있다
> **날짜**: 2026-07-20

각 절은 **"우리 코드의 어디에 해당하는가"**로 시작한다. Spring 코드 인용은 대조를 위한 것이지
설명 그 자체가 아니다.

---

## 0. 크기부터

| | mini-spring | Spring | 배수 |
|---|---|---|---|
| 컨테이너 본체 | `BeanFactory` 267줄 | `DefaultListableBeanFactory` 2,570줄 + `AbstractAutowireCapableBeanFactory` 2,055줄 | 17× |
| 싱글톤 저장소 | `SingletonRegistry` 75줄 | `DefaultSingletonBeanRegistry` 711줄 | 9× |
| 생성자 선택 | `ConstructorResolver` 73줄 | 동명 클래스 1,468줄 | 20× |
| 스캐너 | `ComponentScanner` 174줄 | `ClassPathBeanDefinitionScanner` 393줄 + `ClassPathScanningCandidateComponentProvider` | 4×+ |

클래스 **이름이 같은 것**이 많다. 우연이 아니라 Phase 1~2에서 의도적으로 맞춘 것이고,
덕분에 대조가 쉬웠다.

---

## 1. 스캔 — ASM vs `Class.forName`

### 우리 코드

```java
// ComponentScanner.java:137 부근
return Optional.of(Class.forName(fqcn, false, classLoader));   // initialize=false
```

Phase 1 Day 3에서 이렇게 적어두고 넘어갔다.
> "실제 Spring은 ASM으로 바이트코드 메타데이터만 읽는다. 우리는 `initialize=false`로
> **초기화만 지연**시키는 선에서 타협 — 이 차이를 인지하는 것 자체가 학습 목표."

### Spring

```java
// spring-core/.../classreading/SimpleMetadataReader.java:47
SimpleMetadataReader(Resource resource, @Nullable ClassLoader classLoader) throws IOException {
    SimpleAnnotationMetadataReadingVisitor visitor = new SimpleAnnotationMetadataReadingVisitor(classLoader);
    getClassReader(resource).accept(visitor, PARSING_OPTIONS);   // ← ASM ClassReader
    ...
}
```

`ClassPathScanningCandidateComponentProvider`가 `MetadataReaderFactory`를 통해 이것을 쓴다
(`spring-context/.../ClassPathScanningCandidateComponentProvider.java:129, 301`).
기본 구현은 **`CachingMetadataReaderFactory`** — 캐싱까지 붙어 있다.

### 차이의 크기

우리 방식은 `.class` 파일을 만나면 **전부 JVM에 로드**한다. `@Component`가 없는 클래스도 마찬가지다.
Spring은 바이트코드를 **읽기만** 하고, 후보로 선별된 것만 나중에 로드한다.

| | 우리 | Spring |
|---|---|---|
| 후보 아닌 클래스 | JVM에 로드됨 (메서드 영역 점유) | 로드 안 됨 |
| static 초기화 | 안 됨 (`initialize=false` 덕분) | 안 됨 |
| 링크(verification) | 됨 | 안 됨 |
| 의존 클래스가 없으면 | `LinkageError` 발생 → 우리는 catch로 건너뜀 | 애초에 문제 없음 |

**우리 코드에 `catch (ClassNotFoundException | LinkageError e)`가 필요했던 이유**가 여기서
설명된다. 클래스를 로드하니까 로드가 실패할 수 있는 것이고, ASM으로 읽기만 하면 그 실패 자체가
없다. 예외 처리 코드는 잘못된 접근 방식이 남긴 흔적이었다.

> **배운 것**: "타협했다"고 적어둔 지점이 단순히 성능 문제가 아니라 **에러 처리 코드의 존재
> 이유**까지 만들고 있었다. 접근 방식이 다르면 필요한 방어 코드도 달라진다.

---

## 2. 3단계 캐시 — Day 7의 개념을 실물로

### 우리 코드

```java
// SingletonRegistry.java
private final Map<Class<?>, Object> singletons = new LinkedHashMap<>();  // 완성된 것
private final Set<Class<?>> inCreation = new LinkedHashSet<>();          // 생성 중
```

Day 7 학습 로그에 이렇게 적었다.
> "필드·setter 주입은 객체를 먼저 만들고 나중에 채우므로 미완성 객체의 참조를 먼저 넘길 수 있고,
> 그래서 Spring은 3단계 캐시로 순환을 푼다."

**개념은 맞았다. 그런데 왜 하필 3개인지는 몰랐다.**

### Spring

```java
// spring-beans/.../support/DefaultSingletonBeanRegistry.java:83, 86, 92, 98
private final Map<String, Object> singletonObjects = new ConcurrentHashMap<>(256);        // ①
private final Map<String, ObjectFactory<?>> singletonFactories = new ConcurrentHashMap<>(16);  // ②
private final Map<String, Object> earlySingletonObjects = new ConcurrentHashMap<>(16);    // ③
private final Set<String> singletonsCurrentlyInCreation = ConcurrentHashMap.newKeySet(16);
```

**마지막 줄이 우리 `inCreation`과 정확히 같은 자리다.** 이름까지 거의 같다.

조회 순서 (`DefaultSingletonBeanRegistry.java:193` `getSingleton(String, boolean)`):

```java
Object singletonObject = this.singletonObjects.get(beanName);              // ① 완성품
if (singletonObject == null && isSingletonCurrentlyInCreation(beanName)) {
    singletonObject = this.earlySingletonObjects.get(beanName);            // ③ 이미 만든 조기 참조
    if (singletonObject == null && allowEarlyReference) {
        ...
        ObjectFactory<?> singletonFactory = this.singletonFactories.get(beanName);   // ② 조기 참조 공장
        if (singletonFactory != null) {
            singletonObject = singletonFactory.getObject();
            if (this.singletonFactories.remove(beanName) != null) {
                this.earlySingletonObjects.put(beanName, singletonObject);  // ② → ③ 승격
            }
        }
    }
}
```

### 왜 2개가 아니라 3개인가 — 이번에 알게 된 것

`singletonFactories`에 담기는 것은 **객체가 아니라 공장**이다.

```java
// AbstractAutowireCapableBeanFactory.java:594
addSingletonFactory(beanName, () -> getEarlyBeanReference(beanName, mbd, bean));
```

그리고 `getEarlyBeanReference`는 `SmartInstantiationAwareBeanPostProcessor`를 거친다
(같은 파일 `:969-973`) — **여기서 AOP 프록시가 만들어질 수 있다.**

그래서 세 단계가 각각 필요하다.

| 단계 | 담는 것 | 필요한 이유 |
|---|---|---|
| ② `singletonFactories` | 조기 참조를 **만드는 방법** | 프록시가 필요한지는 실제로 요청받을 때 결정된다. 미리 만들면 낭비 |
| ③ `earlySingletonObjects` | 만들어진 조기 참조 | 여러 빈이 같은 것을 요구할 때 **같은 프록시**를 줘야 한다. ②만 있으면 매번 새로 만들어 동일성이 깨진다 |
| ① `singletonObjects` | 완성품 | 초기화까지 끝난 최종본 |

**②만 있고 ③이 없으면 "조기 참조가 여러 개 생기는" 문제가 생긴다.** 이것이 3단계인 이유였다.
Day 7에는 "미완성 참조를 넘긴다"까지만 이해했고, **프록시 때문에 한 단계가 더 필요하다**는 것은
소스를 보고서야 알았다.

> 우리는 AOP가 없으므로 이 문제 자체가 없다. 그래서 우리 구조가 단순한 것이지
> 우리가 더 잘 만든 게 아니다.

---

## 3. `createBean`이 여러 단계로 쪼개진 이유

### 우리 코드

```java
// BeanFactory.java — createBean()
Constructor<?> constructor = constructorResolver.resolve(beanClass);
Object[] arguments = resolveArguments(beanClass, constructor);
return constructor.newInstance(arguments);
```

세 줄이다. **생성이 곧 완성**이다.

### Spring — `doCreateBean` (`AbstractAutowireCapableBeanFactory.java:540-620` 부근)

```
① createBeanInstance(...)                        인스턴스만 만든다
② applyMergedBeanDefinitionPostProcessors(...)   빈 정의 후처리
③ addSingletonFactory(...)                       조기 참조 노출 (순환 대비)
④ populateBean(...)                              프로퍼티/필드 주입
⑤ initializeBean(...)                            Aware 콜백 → @PostConstruct → 후처리(AOP)
```

**단계마다 `BeanPostProcessor`가 끼어들 자리가 있다.**

### 배운 것 — 확장점은 단계를 쪼개야 생긴다

우리는 생성자 하나로 끝내므로 "빈이 만들어진 직후, 주입 전"이라는 시점 자체가 없다.
`@PostConstruct`도, AOP 프록시도 넣을 자리가 없다 — **기능이 없어서가 아니라 시점이 없어서**다.

> Phase 2 학습 로그에 "확장 지점을 한 메서드로 고립시켰다"고 적었는데, 그것은
> **내가 고칠 자리**를 만든 것이지 **남이 끼어들 자리**를 만든 것이 아니었다.
> 프레임워크의 확장성은 후자다. 둘의 차이를 이번에 구분하게 됐다.

---

## 4. 후보 해소 순서 — 우리 판단의 재평가

### 우리 코드 (`BeanFactory.resolveDefinition`)

1. 이름(`@Qualifier`) 필터
2. 후보 1개면 확정
3. **정확히 일치하는 타입**
4. `@Primary` 하나면 그것
5. 남으면 `NoUniqueBeanException`

### Spring (`DefaultListableBeanFactory.java:1907` `determineAutowireCandidate`)

```java
// Step 1: check primary candidate
String primaryCandidate = determinePrimaryCandidate(candidates, requiredType);
// Step 2a: match bean name against declared dependency name   ← 파라미터 이름!
// Step 2b: match bean name against qualifier-suggested name
// Step 3: check highest priority candidate                    ← @Priority
// Step 4: pick directly registered dependency
```

`@Qualifier`는 이 메서드 **이전에** 이미 후보를 걸러낸다(`isAutowireCandidate` →
`QualifierAnnotationAutowireCandidateResolver`). 그러니 큰 그림에서 순서는:

**`@Qualifier` → `@Primary` → 파라미터 이름 → `@Priority` → 직접 등록된 의존성**

### 대조 결과

| | mini-spring | Spring |
|---|---|---|
| `@Qualifier` 우선 | ✅ | ✅ (더 앞 단계에서 필터) |
| 정확 일치 타입 | 3순위 | **없음** |
| `@Primary` | 4순위 | **1순위** |
| 파라미터 이름 매칭 | 없음 | 있음 (`-parameters` 필요) |
| `@Priority` | 없음 | 있음 |

`@Primary`가 둘일 때 예외를 던지는 것은 양쪽이 같다
(`determinePrimaryCandidate`: `"more than one 'primary' bean found among candidates"`).

### 재평가 — 판단이 바뀌었다

Phase 2에서 "정확 일치 타입을 `@Primary`보다 우선"으로 두고 이렇게 적었다.
> "그 타입을 콕 집어 요청했으면 그 타입을 준다."

소스를 읽고 나서 생각이 바뀌었다. **`@Primary`는 작성자가 명시적으로 표시한 의도**이고,
정확 일치는 **타입 계층에서 우연히 생긴 구조적 사실**이다. 명시적 의도가 우연을 이겨야 한다.
`@Qualifier`가 `@Primary`를 이기는 것과 같은 논리인데, 나는 그 논리를 한 단계 아래에는
일관되게 적용하지 못했다.

> **최종 판단은 Day 16 종합 문서에서 내린다** (계획서 7장). 다만 지금 시점의 잠정 결론은
> **Spring 쪽 순서가 옳다**는 것이고, 근거는 "명시적 의도 > 구조적 우연"이다.

**파라미터 이름 매칭**은 Phase 2 Day 8에서 "여유 있으면"으로 미뤘던 것인데,
Spring에서는 `@Priority`보다도 앞선 Step 2a였다. 생각보다 비중이 큰 규칙이었다.

---

## 5. 우리에게 없는 것들

기능 목록을 세는 것이 아니라, **각각이 어떤 요구에서 생겨났는지** 적는다.

| Spring | 어떤 요구에서 생겼나 | 우리가 없어도 됐던 이유 |
|---|---|---|
| `BeanPostProcessor` | 빈 생성 과정에 **남이 끼어들** 수 있어야 한다 (AOP, `@PostConstruct`, 검증) | 확장 대상이 우리뿐이라 단계를 쪼갤 이유가 없었다 |
| 스코프 (prototype, request…) | 모든 빈이 싱글톤일 수는 없다 | 웹 요청 상태를 빈에 담지 않는 예제만 만들었다 |
| 지연 초기화 (`@Lazy`) | 기동 시간이 문제가 되는 규모 | 빈 3개짜리 앱 |
| `FactoryBean` | 생성 과정이 복잡한 빈(커넥션 풀 등) | 전부 기본 생성자 또는 단순 생성자 |
| `Environment`/프로퍼티 | 설정을 코드 밖으로 | 하드코딩 |
| 이벤트 (`ApplicationEvent`) | 빈 사이의 느슨한 결합 | 직접 참조로 충분 |
| 소멸 콜백 (`@PreDestroy`) | 리소스 정리 | 정리할 리소스가 없다 |
| `@DependsOn`, 별칭, 부모 팩토리 | 대규모 설정의 현실적 요구 | — |

**공통점**: 대부분이 **규모가 커지면서 생기는 요구**다. "Spring은 복잡하다"가 아니라
"Spring은 이런 상황들을 겪은 결과 복잡하다"가 정확한 표현이다.

---

## 6. 이번에 확인한 것 / 틀렸던 것

**맞았던 것**
- `singletonsCurrentlyInCreation`이 우리 `inCreation`과 같은 자리라는 예상 — 이름까지 거의 같았다
- 생성자 주입이 순환을 못 푼다는 것, 필드 주입은 조기 참조로 푼다는 것

**몰랐던 것 / 틀렸던 것**
1. **3단계인 이유가 프록시 때문**이라는 것. Day 7에는 "미완성 참조를 넘긴다"까지만 이해했다
2. **후보 해소 순서에서 `@Primary`가 1순위**라는 것. 우리 순서가 일관성이 부족했다는 것을 인정
3. **ASM 방식이 에러 처리 코드까지 없앤다**는 것. `LinkageError` catch가 우리 방식의 흔적이었다
4. **"확장 지점"과 "확장점"은 다르다**는 것. 내가 고칠 자리 vs 남이 끼어들 자리

---

## 7. 재현 방법

```bash
git clone --depth 1 --branch v6.2.1 https://github.com/spring-projects/spring-framework .spring-source
```

이 문서의 모든 인용은 위 태그 기준이며, `.spring-source/`는 `.gitignore`에 등록되어 있다.
