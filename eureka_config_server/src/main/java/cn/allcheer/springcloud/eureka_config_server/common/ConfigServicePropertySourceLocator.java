package cn.allcheer.springcloud.eureka_config_server.common;

import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.bootstrap.config.PropertySourceLocator;
import org.springframework.core.env.CompositePropertySource;
import org.springframework.core.env.Environment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.PropertySource;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.HashMap;
import java.util.Map;

/**
 * 从数据库加载基础配置的 PropertySourceLocator
 * @author lihui
 */
@Slf4j
public class ConfigServicePropertySourceLocator implements PropertySourceLocator {

    @Override
    public PropertySource<?> locate(Environment environment) {
        CompositePropertySource source = new CompositePropertySource("configService");

        Map<String, String> stringMap = new HashMap<>(5);

        String driverClassName = environment.getProperty("spring.datasource.driver-class-name");
        String url = environment.getProperty("spring.datasource.url");
        String userName = environment.getProperty("spring.datasource.username");
        String pwd = environment.getProperty("spring.datasource.password");

        // 使用 try-with-resources 自动关闭资源
        try {
            Class.forName(driverClassName);

            try (Connection connection = DriverManager.getConnection(url, userName, pwd);
                 Statement statement = connection.createStatement();
                 ResultSet resultSet = statement.executeQuery("SELECT `key`,`value` FROM `base_config_param`")) {

                while (resultSet.next()) {
                    stringMap.put(resultSet.getString("key"), resultSet.getString("value"));
                    log.info("从数据库加载基础配置项: key={}, value={}", resultSet.getString("key"), resultSet.getString("value"));
                }
                log.info("从数据库成功加载 {} 个基础配置项", stringMap.size());
            }
        } catch (ClassNotFoundException e) {
            log.error("数据库驱动类未找到: {}", driverClassName, e);
        } catch (Exception e) {
            log.error("从数据库读取配置异常", e);
        }

        Map<String, Object> objectMap = new HashMap<>(stringMap);
        source.addPropertySource(new MapPropertySource("baseConfig", objectMap));
        return source;
    }
}