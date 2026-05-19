package cn.allcheer.springcloud.eureka_gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * Spring Cloud Gateway 应用程序入口
 * @author lihui
 */
@SpringBootApplication
@EnableDiscoveryClient
public class EurekaGatewayApplication {

	public static void main(String[] args) {
		SpringApplication.run(EurekaGatewayApplication.class, args);
	}
}