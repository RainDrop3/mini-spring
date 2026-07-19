// 루트 프로젝트: 모든 모듈의 공통 설정을 한 곳에 둔다.
//
// Phase 3에서 모듈이 둘(core, web)이 되면서 toolchain/인코딩/JUnit 설정이 중복되기 시작했다.
// 모듈이 늘어날 때마다 같은 블록을 복사하면 언젠가 한쪽만 고치는 실수가 난다.
group = "com.minispring"
version = "1.0-SNAPSHOT"

subprojects {
    // 플러그인을 여기서 적용하므로 각 모듈의 build.gradle.kts에는 plugins 블록이 없다.
    // java가 아니라 java-library인 이유: 모듈 간 의존을 api/implementation으로 구분하기 위함.
    // 어느 의존이 '바깥으로 새어 나가는 API'인지 명시하게 만드는 장치다.
    apply(plugin = "java-library")

    group = rootProject.group
    version = rootProject.version

    repositories {
        mavenCentral()
    }

    configure<JavaPluginExtension> {
        toolchain {
            languageVersion.set(JavaLanguageVersion.of(21))
        }
    }

    // 제약: 본체 코드(mini-spring-core, mini-spring-web)는 순수 JDK만 사용하고
    // 의존성은 테스트 전용 JUnit 5만 허용한다.
    //
    // Phase 4에서 추가된 examples/·benchmarks/는 이 제약의 대상이 아니다 —
    // 비교를 위한 도구이지 프레임워크의 일부가 아니기 때문. 각 모듈이 자기 의존성을 선언한다.
    dependencies {
        "testImplementation"(platform("org.junit:junit-bom:5.10.2"))
        "testImplementation"("org.junit.jupiter:junit-jupiter")
        "testRuntimeOnly"("org.junit.platform:junit-platform-launcher")
    }

    tasks.withType<JavaCompile>().configureEach {
        // 소스 파일은 UTF-8 (데몬 file.encoding은 MS949이므로 반드시 명시해야 한글 주석이 깨지지 않음)
        options.encoding = "UTF-8"

        // 파라미터 이름을 클래스 파일에 남긴다.
        // 자바 컴파일러는 기본적으로 파라미터 이름을 버리고 arg0, arg1로 바꾼다.
        // @RequestParam String name 처럼 이름을 생략한 바인딩을 하려면 반드시 필요하다.
        // Spring Boot가 이 옵션을 기본으로 켜주는 이유.
        options.compilerArgs.add("-parameters")
    }

    tasks.withType<Test>().configureEach {
        useJUnitPlatform()
    }
}
