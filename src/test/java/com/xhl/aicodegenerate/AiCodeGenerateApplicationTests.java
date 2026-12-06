package com.xhl.aicodegenerate;

import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
@EnabledIfSystemProperty(named = "integration.live", matches = "true")
class AiCodeGenerateApplicationTests {

    @Test
    void contextLoads() {
    }

}
