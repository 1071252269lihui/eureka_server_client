# CLAUDE.md - AI 开发助手指南

本文档为 AI 助手（如 Claude）提供项目上下文，便于理解和协助开发。

## 项目定位

这是一个 **Spring Cloud 微服务架构示例项目**，用于学习和演示微服务核心组件的使用方式。项目采用 Maven 多模块结构，包含 9 个独立的微服务模块。

**技术栈**: Spring Boot 3.2.5 + Spring Cloud 2023.0.1 + Java 17

## 架构概览

```
┌─────────────────────────────────────────────────────────────────┐
│                        外部基础设施                               │
│  ┌──────────┐  ┌──────────┐  ┌──────────────────────────────┐  │
│  │  MySQL   │  │ RabbitMQ │  │ Spring Boot Admin (18000)    │  │
│  └──────────┘  └──────────┘  └──────────────────────────────┘  │
└─────────────────────────────────────────────────────────────────┘
                              ↓
┌─────────────────────────────────────────────────────────────────┐
│                    eureka_config_server (19007)                 │
│                    配置中心 - 不注册到 Eureka                     │
│                    base_config_param: 自身配置                   │
│                    config_param: 通过 HTTP API 提供给微服务       │
└─────────────────────────────────────────────────────────────────┘
                              ↓
┌─────────────────────────────────────────────────────────────────┐
│                    eureka_server (19000)                        │
│                    服务注册中心                                   │
│                    从 Config Server HTTP API 获取配置            │
└─────────────────────────────────────────────────────────────────┘
                              ↓
┌──────────────┐  ┌──────────────┐  ┌──────────────────────────┐
│ client_one   │  │ client_two   │  │ eureka_gateway (19006)   │
│ (19001)      │  │ (19002)      │  │ Spring Cloud Gateway     │
│ 服务提供者    │  │ 服务提供者    │  │ Token 过滤 + 路由        │
└──────────────┘  └──────────────┘  └──────────────────────────┘
        ↓                  ↓                    ↓
┌─────────────────────────────────────────────────────────────────┐
│  ┌────────────────────┐    ┌────────────────────────────────┐  │
│  │ feign_consumer     │    │ ribbon_consumer                │  │
│  │ (19004)            │    │ (19005)                        │  │
│  │ Feign + Resilience4j│   │ LoadBalancer + Resilience4j    │  │
│  └────────────────────┘    └────────────────────────────────┘  │
│                    服务消费者层                                  │
└─────────────────────────────────────────────────────────────────┘
```

## 模块职责速查

| 模块 | 端口 | 核心依赖 | 职责 |
|------|------|----------|------|
| `eureka_server` | 19000 | eureka-server, config-client, bus-amqp, admin-client | 服务注册中心 |
| `eureka_config_server` | 19007 | config-server, bootstrap, mysql, admin-client | 配置中心 (不注册 Eureka) |
| `eureka_gateway` | 19006 | gateway, eureka-client, config-client, admin-client | Spring Cloud Gateway |
| `eureka_client` | 19001 | web, eureka-client, config-client, actuator, admin-client | 服务提供者实例 0 |
| `eureka_client_one` | 19002 | web, eureka-client, config-client, actuator, admin-client | 服务提供者实例 1 |
| `eureka_client_two` | 19003 | web, eureka-client, config-client, actuator, admin-client | 服务提供者实例 2 |
| `eureka_feign_consumer` | 19004 | openfeign, eureka-client, config-client, resilience4j, bus-amqp, admin-client | Feign 消费者 |
| `eureka_ribbon_consumer` | 19005 | loadbalancer, eureka-client, config-client, resilience4j, bus-amqp, admin-client | LoadBalancer 消费者 |
| `eureka_admin_server` | 18000 | web, admin-server | 监控面板 (独立运行) |

## 配置中心架构

### 两张配置表的作用

| 表名 | 用途 | 加载方式 |
|------|------|----------|
| `base_config_param` | Config Server **自身**的基础配置 | Bootstrap 阶段直接 JDBC 查询 |
| `config_param` | 各微服务的配置 | 微服务通过 HTTP API 请求时查询 |

### 配置加载流程

```
微服务启动流程：
─────────────────────────────────────────────────────
1. bootstrap.properties 加载
   - spring.application.name=eureka-server
   - spring.cloud.config.uri=http://127.0.0.1:19007

2. 请求 Config Server HTTP API
   GET http://127.0.0.1:19007/eureka-server/dev

3. Config Server 查询 config_param 表
   WHERE application='eureka-server' AND profile='dev'
   以及 application='application' AND profile='default'

4. 返回配置给微服务
─────────────────────────────────────────────────────

Config Server 自身启动流程：
─────────────────────────────────────────────────────
1. Bootstrap 阶段
   ConfigServicePropertySourceLocator 直接 JDBC 查询
   base_config_param 表

2. 获取 RabbitMQ 等基础配置
─────────────────────────────────────────────────────
```

## 依赖管理策略

**父 pom 只包含全局通用依赖**：
- `spring-boot-starter-test` (test scope)
- `lombok` (provided scope)

**各模块按需声明依赖**，避免继承不必要的依赖。

### 独立服务配置

以下服务作为基础设施，不需要注册到 Eureka 或连接 Config Server：

| 服务 | 禁用配置 |
|------|----------|
| `eureka_config_server` | `eureka.client.enabled=false` |
| `eureka_admin_server` | `eureka.client.enabled=false`, `spring.cloud.config.enabled=false`, `spring.cloud.stream.enabled=false` |

## Spring Cloud Bus 配置动态刷新

当配置中心数据库配置变更时，通过 RabbitMQ 广播刷新事件：

```bash
# 触发配置刷新
curl -X POST http://localhost:19000/actuator/busrefresh
```

所有订阅了 Spring Cloud Bus 的微服务会自动获取最新配置，无需重启。

## 关键代码模式

### 1. Feign 服务调用模式

```java
@FeignClient(value = "服务名", fallback = 回退类.class)
public interface XxxService {
    @GetMapping("/path")
    String method();
}

@Component
public class XxxServiceFallBack implements XxxService {
    @Override
    public String method() {
        return "fallback response";
    }
}
```

### 2. LoadBalancer + RestTemplate 模式

```java
@Bean
@LoadBalanced
public RestTemplate restTemplate() {
    return new RestTemplate();
}

@CircuitBreaker(name = "backendA", fallbackMethod = "defaultFallBack")
public String call() {
    return restTemplate.getForObject("http://服务名/path", String.class);
}
```

### 3. Spring Cloud Gateway 过滤器模式

```java
@Component
public class TokenGatewayFilterFactory extends AbstractGatewayFilterFactory<Config> {
    @Override
    public GatewayFilter apply(Config config) {
        return (exchange, chain) -> {
            String token = exchange.getRequest().getQueryParams().getFirst("token");
            if (token == null || token.isEmpty()) {
                exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
                return exchange.getResponse().setComplete();
            }
            return chain.filter(exchange);
        };
    }
}
```

## 配置文件约定

### bootstrap.properties 用途

用于启动时从配置中心获取外部配置。**注意**：Spring Boot 3.x 需要添加 `spring-cloud-starter-bootstrap` 依赖。

```properties
spring.application.name=服务名
spring.profiles.active=环境
spring.cloud.config.enabled=true
spring.cloud.config.uri=http://127.0.0.1:19007
```

### 环境变量配置

敏感配置使用环境变量，提供默认值：

```properties
spring.datasource.username=${DB_USERNAME:root}
spring.datasource.password=${DB_PASSWORD:test}
```

## 服务依赖关系

```
启动依赖链:
MySQL/RabbitMQ → config_server (19007) → eureka_server (19000) → admin_server (18000)
                                              ↓
                                      client_one/client_two
                                              ↓
                                      feign_consumer/ribbon_consumer
                                              ↓
                                          gateway (可选)
```

## 开发注意事项

### 1. 版本兼容性

- Spring Boot 3.2.5 + Spring Cloud 2023.0.1 是固定版本组合
- 需要 Java 17+
- 不要随意升级版本，可能导致兼容性问题

### 2. Bootstrap 配置

Spring Boot 3.x 默认不加载 `bootstrap.properties`，需要：
- 添加 `spring-cloud-starter-bootstrap` 依赖
- 或使用 `spring.config.import` 属性

### 端口分配

- 18000: Admin Server
- 19000: Eureka Server
- 19001-19003: 服务提供者 (client, client_one, client_two)
- 19004-19005: 服务消费者 (feign, ribbon)
- 19006: Gateway 网关
- 19007: Config Server

### 4. 服务命名约定

- 服务名使用小写 + 连字符: `eureka-client-provider`
- 模块名使用下划线: `eureka_client_one`

### 5. 包结构

所有模块使用统一包前缀: `cn.allcheer.springcloud`

```
cn.allcheer.springcloud.{模块名}/
├── {模块名}Application.java      # 启动类
├── controller/                   # 控制器
├── service/                      # 服务层 (Feign 客户端)
├── config/                       # 配置类
├── fallback/                     # Resilience4j 回退类
└── common/                       # 公共组件
```

### 6. 代码规范

- 使用构造器注入替代 `@Autowired` 字段注入
- 使用 try-with-resources 管理资源
- 测试类使用 JUnit 5 (`org.junit.jupiter.api.Test`)
- 命名空间使用 `jakarta.*` 而非 `javax.*`

## 常见开发任务

### 添加新服务提供者

1. 创建新模块，继承父 pom
2. 添加 `spring-boot-starter-web`, `spring-cloud-starter-netflix-eureka-client` 依赖
3. 配置 `application.properties`:
   - `server.port` (新端口)
   - `spring.application.name` (与现有提供者相同实现负载均衡)
4. 实现业务 Controller

### 添加新服务消费者

1. 选择 Feign 或 LoadBalancer 方式
2. 配置 Resilience4j 熔断回退
3. 如需网关路由，在 Gateway 添加路由配置

### 添加 Gateway 路由

```yaml
spring:
  cloud:
    gateway:
      routes:
        - id: 路由名
          uri: lb://服务名
          predicates:
            - Path=/路径/**
```

### 添加配置中心配置项

**公共配置**（所有微服务共享，application=default）：
```sql
INSERT INTO config_param (application, profile, key, value)
VALUES ('application', 'default', 'eureka.client.service-url', 'http://localhost:19000/eureka');
```

**应用特定配置**：
```sql
INSERT INTO config_param (application, profile, key, value)
VALUES ('eureka-server', 'dev', 'server.port', '19000');
```

**Config Server 自身配置**（base_config_param 表）：
```sql
INSERT INTO base_config_param (key, value)
VALUES ('spring.rabbitmq.host', 'localhost');
```

## 测试验证

### 验证服务注册

访问 Eureka Dashboard: http://localhost:19000

### 验证负载均衡

多次调用消费者接口，观察返回的端口变化 (19001/19002)

### 验证熔断

停止服务提供者，调用消费者接口，应返回回退响应

### 验证网关过滤

不带 token 调用网关接口，应返回 401

### 验证配置动态刷新

```bash
# 修改配置中心数据库配置
# 触发刷新
curl -X POST http://localhost:19000/actuator/busrefresh
# 验证服务获取到新配置
```

## 升级要点

从 Spring Boot 2.x 升级至 3.x 的主要变更：

1. **Java 版本**: 需要 Java 17+
2. **命名空间**: `javax.*` → `jakarta.*`
3. **Bootstrap 配置**: 需要添加 `spring-cloud-starter-bootstrap` 依赖
4. **注解变更**: `@EnableEurekaClient` 已弃用，自动注册
5. **组件迁移**:
   - Zuul → Spring Cloud Gateway
   - Ribbon → Spring Cloud LoadBalancer
   - Hystrix → Resilience4j
6. **测试框架**: JUnit 4 → JUnit 5
7. **配置改进**: 环境变量替代硬编码，添加默认值

## 作者

lihui