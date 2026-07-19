// 성능 측정 모듈. 본체가 아니므로 "순수 JDK만" 제약의 대상이 아니다.
//
// 왜 손으로 짠 반복문이 아니라 JMH인가:
// JIT 워밍업 부족, 죽은 코드 제거, 상수 폴딩 때문에 직접 짠 마이크로벤치마크는
// 자주 틀린 숫자를 준다. 측정 대상이 통째로 최적화되어 사라지면 "무한히 빠르다"가 나온다.
// JMH는 그 함정들을 막으려고 존재한다.
dependencies {
    "implementation"(project(":mini-spring-web"))
    "implementation"("org.openjdk.jmh:jmh-core:1.37")
    "annotationProcessor"("org.openjdk.jmh:jmh-generator-annprocess:1.37")
}

// 빈 개수에 따른 기동 시간을 재려면 빈이 10개, 100개, 500개인 패키지가 필요하다.
// 손으로 610개 파일을 만들 수는 없으므로 빌드 시점에 생성한다(저장소에는 남지 않는다).
val generatedBeansDir = layout.buildDirectory.dir("generated/sources/beans")

val generateBeans = tasks.register("generateBeans") {
    val outputDir = generatedBeansDir
    outputs.dir(outputDir)
    doLast {
        val root = outputDir.get().asFile
        root.deleteRecursively()
        listOf(10, 100, 500).forEach { count ->
            val packageName = "com.example.bench.beans.p$count"
            val dir = root.resolve(packageName.replace('.', '/'))
            dir.mkdirs()
            (1..count).forEach { index ->
                dir.resolve("Bean$index.java").writeText(
                    """
                    package $packageName;

                    import com.minispring.annotation.Component;

                    @Component
                    public class Bean$index {
                    }
                    """.trimIndent()
                )
            }
        }
    }
}

sourceSets["main"].java.srcDir(generatedBeansDir)
tasks.named("compileJava") { dependsOn(generateBeans) }

tasks.register<JavaExec>("jmh") {
    group = "verification"
    description = "JMH 벤치마크 실행"
    mainClass.set("org.openjdk.jmh.Main")
    classpath = sourceSets["main"].runtimeClasspath
    // 기본값(5 포크 × 5+5 반복 × 10초)은 너무 오래 걸린다. 그렇다고 너무 줄이면
    // 오차 범위가 측정값만큼 커져서 아무 말도 할 수 없게 된다 —
    // 처음 -f 1 -wi 3 -i 3으로 돌렸더니 "425 ± 492 ns/op" 같은 결과가 나왔다.
    // 포크 2회 이상이어야 JIT 컴파일 경로 차이에 따른 편차도 드러난다.
    args = listOf("-f", "2", "-wi", "5", "-i", "5", "-w", "1s", "-r", "2s", "-rf", "text")
}
