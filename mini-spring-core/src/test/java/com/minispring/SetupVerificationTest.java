package com.minispring;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 환경 세팅 검증: JDK 21 + JUnit 5가 Gradle Wrapper로 정상 동작하는지 확인.
 */
class SetupVerificationTest {

    @Test
    void junit5가_동작한다() {
        assertEquals(2, 1 + 1);
    }

    @Test
    void java_21에서_실행된다() {
        assertTrue(Runtime.version().feature() >= 21,
                "Java 21 이상이어야 합니다. 현재: " + Runtime.version());
    }
}
