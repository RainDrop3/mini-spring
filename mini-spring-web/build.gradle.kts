// 공통 설정은 루트 build.gradle.kts의 subprojects 블록에 있다.
//
// 의존 방향: web → core (가능). core → web (불가).
// 반대 방향을 넣어보면 Gradle이 순환 의존으로 빌드를 거부한다 —
// 계층을 지키는 것이 규율이 아니라 '구조'가 되는 지점.
//
// 문자열 표기("api")를 쓰는 이유: java 플러그인을 이 스크립트의 plugins 블록이 아니라
// 루트의 subprojects에서 적용하므로, 타입 안전 접근자(api/implementation)가 생성되지 않는다.
dependencies {
    // api인 이유: web을 쓰는 쪽은 core의 BeanFactory·어노테이션을 직접 다루게 된다.
    // implementation으로 감추면 사용자가 core를 따로 의존해야 한다.
    "api"(project(":mini-spring-core"))
}
