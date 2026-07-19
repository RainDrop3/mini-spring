rootProject.name = "mini-spring"

// 본체 — 순수 JDK 제약이 적용되는 모듈
include("mini-spring-core")
include("mini-spring-web")

// 비교를 위한 도구 — 프레임워크의 일부가 아니므로 외부 의존성을 허용한다 (Phase 4)
include("examples:example-minispring")
include("examples:example-springboot")

include("benchmarks")
