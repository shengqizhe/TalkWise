package com.example.lecture;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** 最小测试基线：项目声明并要求 Java 17 运行。 */
class Java17BaselineTest {
    @Test
    void runtimeIsJava17OrNewer() {
        assertTrue(Runtime.version().feature() >= 17,
                "后端测试必须使用 Java 17 或更高版本");
    }
}
