plugins {
    id("java")
}

group = "com.minispring"
version = "1.0-SNAPSHOT"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

repositories {
    mavenCentral()
}

// 제약: 본체 코드는 순수 JDK만 사용. 의존성은 테스트 전용 JUnit 5만 허용.
dependencies {
    testImplementation(platform("org.junit:junit-bom:5.10.2"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

// 소스 파일은 UTF-8 (데몬 file.encoding은 MS949이므로 반드시 명시해야 한글 주석이 깨지지 않음)
tasks.withType<JavaCompile> {
    options.encoding = "UTF-8"
}

tasks.test {
    useJUnitPlatform()
}
