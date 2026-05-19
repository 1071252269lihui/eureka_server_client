package cn.allcheer.springcloud.eureka_ribbon_consumer.controller;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestTemplate;

/**
 * 服务消费者控制器 - 使用 Resilience4j 熔断
 * @author lihui
 */
@RestController
public class HomeClientController {

    private static final String SERVICE_NAME = "eureka-client-provider";

    @Autowired
    private RestTemplate restTemplate;

    @CircuitBreaker(name = SERVICE_NAME, fallbackMethod = "fallback")
    @GetMapping("/home")
    public String hello() {
        return restTemplate.getForObject("http://" + SERVICE_NAME + "/", String.class);
    }

    /**
     * 熔断回退方法
     */
    public String fallback(Exception e) {
        return "ribbon + resilience4j failed: " + e.getMessage();
    }
}