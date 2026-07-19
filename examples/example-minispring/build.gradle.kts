// mini-spring으로 만든 예제 앱. 프레임워크 본체 외에는 아무 의존성도 없다.
dependencies {
    "implementation"(project(":mini-spring-web"))
}

tasks.register<JavaExec>("run") {
    group = "application"
    description = "예제 앱을 8080 포트로 띄운다"
    mainClass.set("com.example.minispring.MemberApplication")
    classpath = sourceSets["main"].runtimeClasspath
}
