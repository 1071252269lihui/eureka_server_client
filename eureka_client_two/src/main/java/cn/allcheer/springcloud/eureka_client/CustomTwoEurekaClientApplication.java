package cn.allcheer.springcloud.eureka_client;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Eureka 客户端服务提供者实例2
 * @author lihui
 */
@SpringBootApplication
public class CustomTwoEurekaClientApplication {

	public static void main(String[] args) {
		SpringApplication.run(CustomTwoEurekaClientApplication.class, args);
	}
}