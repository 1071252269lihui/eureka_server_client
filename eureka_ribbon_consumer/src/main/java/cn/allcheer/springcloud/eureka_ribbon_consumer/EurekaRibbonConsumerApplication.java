package cn.allcheer.springcloud.eureka_ribbon_consumer;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.web.client.RestTemplate;

/**
 * 服务消费者 - 使用 RestTemplate + LoadBalancer + Resilience4j
 * @author lihui
 */
@SpringBootApplication
@EnableDiscoveryClient
public class EurekaRibbonConsumerApplication {

	@Bean
	@LoadBalanced
	public RestTemplate restTemplate() {
		return new RestTemplate();
	}

	public static void main(String[] args) {
		SpringApplication.run(EurekaRibbonConsumerApplication.class, args);
	}
}