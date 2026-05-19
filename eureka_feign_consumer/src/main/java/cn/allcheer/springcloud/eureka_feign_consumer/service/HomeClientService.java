package cn.allcheer.springcloud.eureka_feign_consumer.service;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Feign 客户端接口 - 调用服务提供者
 * @author lihui
 */
@FeignClient(value = "eureka-client-provider")
public interface HomeClientService {

    @GetMapping("/")
    String consumer();
}