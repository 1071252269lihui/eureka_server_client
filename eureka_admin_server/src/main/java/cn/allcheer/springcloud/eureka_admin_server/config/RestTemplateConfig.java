package cn.allcheer.springcloud.eureka_admin_server.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.converter.StringHttpMessageConverter;
import org.springframework.web.client.RestTemplate;

import java.nio.charset.StandardCharsets;

/**
 * @author lihui
 */
@Configuration
public class RestTemplateConfig {

    @SuppressWarnings("null")
    @Bean
    public RestTemplate restTemplate() {
        RestTemplate restTemplate = new RestTemplate();
        // 移除默认的 StringHttpMessageConverter 并添加 UTF-8 版本
        restTemplate.getMessageConverters()
                .removeIf(converter -> converter instanceof StringHttpMessageConverter);
        restTemplate.getMessageConverters()
                .add(new StringHttpMessageConverter(StandardCharsets.UTF_8));
        return restTemplate;
    }
}
