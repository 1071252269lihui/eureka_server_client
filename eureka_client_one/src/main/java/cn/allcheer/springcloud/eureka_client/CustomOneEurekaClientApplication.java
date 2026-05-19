package cn.allcheer.springcloud.eureka_client;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Eureka 客户端服务提供者实例1
 * @author lihui
 */
@SpringBootApplication
public class CustomOneEurekaClientApplication {

	public static void main(String[] args) {
		SpringApplication.run(CustomOneEurekaClientApplication.class, args);
	}
}