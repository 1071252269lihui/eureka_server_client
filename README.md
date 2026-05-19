# Spring Cloud Eureka 微服务示例项目

## 项目概述

这是一个基于 **Spring Boot 3.2.5** 和 **Spring Cloud 2023.0.1** 的微服务架构示例项目，演示了 Eureka 服务注册与发现、Config 配置中心、Spring Cloud Gateway 网关、Feign 和 Spring Cloud LoadBalancer 服务调用、Resilience4j 熔断器、Spring Cloud Bus 配置动态刷新、以及 Spring Boot Admin 监控等核心组件的使用。

**重要更新**: 项目已从 Spring Boot 2.0.4 升级至 Spring Boot 3.2.5，主要变更包括：
- Java 8 → Java 17
- Netflix Zuul → Spring Cloud Gateway
- Netflix Ribbon → Spring Cloud LoadBalancer
- Netflix Hystrix → Resilience4j
- javax → jakarta 命名空间

## 项目结构

```
eureka_server_client/
├── eureka_server/           # Eureka 服务注册中心 (端口: 19000)
├── eureka_config_server/    # 配置中心服务 (端口: 19007)
├── eureka_gateway/          # Spring Cloud Gateway API 网关 (端口: 19006)
├── eureka_client/           # 服务提供者示例 (端口: 19001)
├── eureka_client_one/       # 服务提供者实例1 (端口: 19002)
├── eureka_client_two/       # 服务提供者实例2 (端口: 19003)
├── eureka_feign_consumer/   # Feign 服务消费者 (端口: 19004)
├── eureka_ribbon_consumer/  # LoadBalancer 服务消费者 (端口: 19005)
└── eureka_admin_server/     # Spring Boot Admin 监控服务 (端口: 18000)
```

## 模块说明

### 1. eureka_server - 服务注册中心

核心服务注册中心，所有微服务都向此注册。

- **端口**: 19000
- **主要注解**: `@EnableEurekaServer`
- **依赖**: `spring-cloud-starter-netflix-eureka-server`, `spring-cloud-starter-config`, `spring-cloud-starter-bus-amqp`, `spring-boot-admin-starter-client`
- **配置要点**:
  - `eureka.client.register-with-eureka=false` - 不向自己注册
  - `eureka.client.fetch-registry=false` - 不拉取注册表
- **配置来源**: 从 Config Server HTTP API 获取 RabbitMQ、Admin Server 等配置

### 2. eureka_config_server - 配置中心

基于数据库的分布式配置中心，支持动态配置管理。

- **端口**: 19007
- **主要注解**: `@EnableConfigServer`
- **依赖**: `spring-cloud-config-server`, `spring-cloud-starter-bootstrap`, `mysql-connector-j`
- **配置存储**: MySQL 数据库
- **核心类**:
  - `DataConfigEnvironmentRepository` - 从 `config_param` 表读取配置，通过 HTTP API 提供给微服务
  - `ConfigServicePropertySourceLocator` - Bootstrap 阶段从 `base_config_param` 表加载 Config Server 自身配置
- **注意**: Config Server 作为基础设施，不注册到 Eureka

### 3. eureka_gateway - API 网关

Spring Cloud Gateway 网关服务，提供统一入口和请求过滤。

- **端口**: 19006
- **依赖**: `spring-cloud-starter-gateway`, `spring-cloud-starter-netflix-eureka-client`
- **路由配置**:
  - `/feign/**` → `eureka-feign-consumer`
  - `/ribbon/**` → `eureka-ribbon-consumer`
- **过滤器**: `TokenGatewayFilterFactory` - Token 验证过滤器

### 4. eureka_client / eureka_client_one / eureka_client_two - 服务提供者

三个相同的服务提供者实例，用于演示负载均衡。

- **端口**: 19001 / 19002 / 19003
- **服务名**: `eureka-client-provider`
- **依赖**: `spring-boot-starter-web`, `spring-cloud-starter-netflix-eureka-client`, `spring-cloud-starter-config`, `spring-boot-starter-actuator`, `spring-boot-admin-starter-client`
- **接口**: `GET /` - 返回 `"Hello world, port: {端口}"`
- **配置来源**: 从 Config Server HTTP API 获取公共配置

### 5. eureka_feign_consumer - Feign 消费者

使用 Feign 声明式客户端调用服务，集成 Resilience4j 熔断。

- **端口**: 19004
- **依赖**: `spring-cloud-starter-openfeign`, `spring-cloud-starter-netflix-eureka-client`, `resilience4j-spring-boot3`, `spring-cloud-starter-bus-amqp`
- **Feign 客户端**: `HomeClientService`
- **熔断**: `@CircuitBreaker` (Resilience4j)

### 6. eureka_ribbon_consumer - LoadBalancer 消费者

使用 Spring Cloud LoadBalancer + RestTemplate 调用服务，集成 Resilience4j 熔断。

- **端口**: 19005
- **依赖**: `spring-cloud-starter-loadbalancer`, `spring-cloud-starter-netflix-eureka-client`, `resilience4j-spring-boot3`, `spring-cloud-starter-bus-amqp`
- **RestTemplate**: `@LoadBalanced` 注解实现负载均衡
- **熔断**: `@CircuitBreaker` (Resilience4j)

### 7. eureka_admin_server - 监控服务

Spring Boot Admin 监控面板，独立运行，监控所有微服务状态。

- **端口**: 18000
- **依赖**: `spring-boot-starter-web`, `spring-boot-admin-starter-server`
- **注意**: Admin Server 是独立服务，不需要 Eureka、Config、RabbitMQ

## 技术栈

| 技术 | 版本 |
|------|------|
| Java | 17+ |
| Spring Boot | 3.2.5 |
| Spring Cloud | 2023.0.1 |
| Spring Cloud Gateway | 4.1.x |
| Spring Cloud LoadBalancer | 4.1.x |
| Spring Cloud Bus | 4.1.x |
| Resilience4j | 2.2.x |
| Spring Boot Admin | 3.3.x |
| Lombok | 1.18.32 |
| MySQL | - |
| RabbitMQ | - |

## 依赖管理

项目采用 Maven 多模块结构，父 pom 只包含所有模块通用的依赖：

**全局依赖**：
- `spring-boot-starter-test` (test scope)
- `lombok` (provided scope)

**各模块按需声明依赖**，避免继承不必要的依赖。例如：
- `eureka_admin_server` 只依赖 web 和 admin-server
- `eureka_config_server` 只依赖 web、config-server、jdbc、mysql

## 启动顺序

1. **启动 MySQL 数据库** - 配置中心需要
2. **启动 RabbitMQ** - Spring Cloud Bus 需要
3. **启动 eureka_config_server** - 配置中心 (端口 19007)
4. **启动 eureka_server** - 服务注册中心 (端口 19000)
5. **启动 eureka_admin_server** - 监控服务 (端口 18000)
6. **启动服务提供者** - eureka_client_one / eureka_client_two
7. **启动服务消费者** - eureka_feign_consumer / eureka_ribbon_consumer
8. **启动 eureka_gateway** - API 网关 (可选)

## 配置说明

### 配置中心数据库表结构

```sql
-- 基础配置表（Config Server 自身 Bootstrap 阶段加载）
-- 用于 Config Server 获取 RabbitMQ、Admin Server 等基础配置
CREATE TABLE base_config_param (
    `key` VARCHAR(100),
    `value` VARCHAR(500)
);

-- 示例数据
INSERT INTO base_config_param VALUES 
('spring.rabbitmq.host', 'localhost'),
('spring.rabbitmq.port', '5672'),
('spring.rabbitmq.username', 'guest'),
('spring.rabbitmq.password', 'guest'),
('spring.boot.admin.client.url', 'http://localhost:18000');

-- 应用配置表（微服务通过 HTTP API 获取）
-- 各微服务请求 GET /{application}/{profile} 时查询此表
CREATE TABLE config_param (
    `application` VARCHAR(100),  -- 应用名，如 'eureka-server' 或 'application'（公共配置）
    `profile` VARCHAR(50),       -- 环境，如 'dev', 'default'
    `key` VARCHAR(100),
    `value` VARCHAR(500)
);

-- 公共配置示例（所有微服务共享）
INSERT INTO config_param VALUES 
('application', 'default', 'eureka.client.service-url', 'http://localhost:19000/eureka'),
('application', 'default', 'spring.boot.admin.client.url', 'http://localhost:18000'),
('application', 'default', 'spring.rabbitmq.host', 'localhost'),
('application', 'default', 'spring.rabbitmq.port', '5672'),
('application', 'default', 'spring.rabbitmq.username', 'guest'),
('application', 'default', 'spring.rabbitmq.password', 'guest'),
('application', 'default', 'resilience4j.circuitbreaker.sliding-window-size', '10'),
('application', 'default', 'resilience4j.circuitbreaker.failure-rate-threshold', '50'),
('application', 'default', 'resilience4j.circuitbreaker.wait-duration-in-open-state', '10s'),
('application', 'default', 'resilience4j.circuitbreaker.permitted-number-of-calls-in-half-open-state', '3');

-- 应用特定配置示例
INSERT INTO config_param VALUES 
('eureka-server', 'dev', 'server.port', '19000');
```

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

### 环境变量配置

在 `.env` 文件或 launch.json 中配置：

| 环境变量 | 默认值 | 说明 |
|----------|--------|------|
| `DB_HOST` | `127.0.0.1` | 数据库主机 |
| `DB_PORT` | `3306` | 数据库端口 |
| `DB_NAME` | `spring_cloud_eureka_config_server` | 数据库名 |
| `DB_USERNAME` | `root` | 数据库用户名 |
| `DB_PASSWORD` | `test` | 数据库密码 |
| `CONFIG_SERVER_PORT` | `19007` | 配置中心端口 |

### VS Code 调试配置

在 `.vscode/launch.json` 中使用 `envFile` 加载环境变量：

```json
{
    "type": "java",
    "name": "EurekaConfigServerApplication",
    "request": "launch",
    "mainClass": "cn.allcheer.springcloud.eureka_config_server.EurekaConfigServerApplication",
    "projectName": "eureka_config_server",
    "envFile": "${workspaceFolder}/.env"
}
```

### Spring Cloud Bus 配置动态刷新

当配置中心数据库配置变更时，通过 RabbitMQ 广播刷新事件：

```bash
# 触发配置刷新（向任意服务发送请求）
curl -X POST http://localhost:19000/actuator/busrefresh
```

所有订阅了 Spring Cloud Bus 的微服务会自动获取最新配置。

## API 示例

### 通过网关访问

```bash
# Feign 消费者 (需要 token)
curl "http://localhost:19006/feign/home?token=xxx"

# LoadBalancer 消费者 (需要 token)
curl "http://localhost:19006/ribbon/home?token=xxx"
```

### 直接访问服务

```bash
# Feign 消费者
curl http://localhost:19004/home

# LoadBalancer 消费者
curl http://localhost:19005/home

# 服务提供者
curl http://localhost:19001/
curl http://localhost:19002/
```

## 构建与运行

```bash
# 构建所有模块
mvn clean package

# 运行单个模块
mvn spring-boot:run -pl eureka_server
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

## 许可证

示例项目，仅供学习参考。