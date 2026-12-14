package com.vutientrinh.cdms;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class CdmsServiceApplicationTests {
	@Test
	void contextLoads() {
	}

}
