// 공통 설정(java-library 플러그인, toolchain, UTF-8, -parameters, JUnit)은
// 루트 build.gradle.kts의 subprojects 블록에 있다.
//
// core는 아무것에도 의존하지 않는다 — 이 모듈이 의존 그래프의 바닥이다.
//
// 실험 기록: 여기에 api(project(":mini-spring-web"))를 넣어보면 Gradle이
//   "Circular dependency between the following tasks: :mini-spring-core:compileJava ..."
// 로 빌드를 거부한다. 계층 방향이 규율이 아니라 구조로 강제된다는 것.
