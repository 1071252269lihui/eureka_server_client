package cn.allcheer.springcloud.eureka_config_server;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class EurekaConfigServerApplicationTests {

	@Test
	void contextLoads() {
		// 验证 Spring 应用上下文能够成功加载
		Assertions.assertTrue(true, "应用上下文加载成功");
	}

}