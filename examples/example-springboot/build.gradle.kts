// 같은 기능을 실제 Spring Boot로 만든 예제.
// 이 모듈은 "본체 코드는 순수 JDK만" 제약의 대상이 아니다 — 비교 대상이기 때문.
//
// Spring Boot Gradle 플러그인은 쓰지 않는다(bootJar/의존성 관리용).
// 버전을 직접 적으면 BOM이 무엇을 해주는지도 함께 보인다.
dependencies {
    "implementation"(platform("org.springframework.boot:spring-boot-dependencies:3.4.1"))
    "implementation"("org.springframework.boot:spring-boot-starter-web")
}

tasks.register<JavaExec>("run") {
    group = "application"
    description = "Spring Boot 예제 앱을 8081 포트로 띄운다"
    mainClass.set("com.example.springboot.MemberApplication")
    classpath = sourceSets["main"].runtimeClasspath
}

/** 의존성 개수 비교용 — Phase 4 문서에 넣을 숫자를 뽑는다. */
tasks.register("countDependencies") {
    group = "verification"
    doLast {
        val jars = configurations.getByName("runtimeClasspath").resolve()
        println("runtime JAR 개수: ${jars.size}")
        println("총 크기: ${jars.sumOf { it.length() } / 1024 / 1024} MB")
    }
}
