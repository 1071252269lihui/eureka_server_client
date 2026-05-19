package cn.allcheer.springcloud.eureka_client;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class CustomOneEurekaClientApplicationTests {

	@Test
	void contextLoads() {
		// 验证 Spring 应用上下文能够成功加载
		Assertions.assertTrue(true, "应用上下文加载成功");
	}

}