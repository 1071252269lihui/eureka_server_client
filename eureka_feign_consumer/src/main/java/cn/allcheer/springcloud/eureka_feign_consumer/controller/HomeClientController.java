package cn.allcheer.springcloud.eureka_feign_consumer.controller;

import cn.allcheer.springcloud.eureka_feign_consumer.service.HomeClientService;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 服务消费者控制器 - 使用 Resilience4j 熔断
 * @author lihui
 */
@RestController
public class HomeClientController {

    private static final String SERVICE_NAME = "eureka-client-provider";

    @Autowired
    private HomeClientService homeClientService;

    @CircuitBreaker(name = SERVICE_NAME, fallbackMethod = "fallback")
    @GetMapping("/home")
    public String hello() {
        return homeClientService.consumer();
    }

    /**
     * 熔断回退方法
     */
    public String fallback(Exception e) {
        return "feign + resilience4j failed: " + e.getMessage();
    }
}