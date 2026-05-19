# eureka_config_server - 配置中心服务

## 概述

基于数据库的分布式配置中心，支持动态配置管理。使用 Spring Cloud Config Server 实现，配置存储在 MySQL 数据库中。

**重要说明**：Config Server 作为基础设施，不注册到 Eureka，独立运行。

## 配置加载流程

### 整体架构

```
┌─────────────────────────────────────────────────────────────────────┐
│                        配置加载流程                                   │
└─────────────────────────────────────────────────────────────────────┘

Config Server 自身启动流程
─────────────────────────────
    │
    ▼
┌─────────────────────────────────────────┐
│ 1. bootstrap.properties 加载            │
│    - server.port=${CONFIG_SERVER_PORT:19007}
│    - spring.profiles.active=dataConfig,dev
│    - spring.cloud.config.server.jdbc.sql=...
└─────────────────────────────────────────┘
    │
    ▼
┌─────────────────────────────────────────┐
│ 2. spring.factories 读取                │
│    BootstrapConfiguration=              │
│      ConfigServicePropertySourceLocator │
└─────────────────────────────────────────┘
    │
    ▼
┌─────────────────────────────────────────┐
│ 3. ConfigServicePropertySourceLocator   │
│    从 base_config_param 表加载基础配置   │
│    (RabbitMQ 等)                        │
│    【Config Server 自身使用】            │
└─────────────────────────────────────────┘
    │
    ▼
┌─────────────────────────────────────────┐
│ 4. application.properties 加载          │
│    - 数据库连接配置                      │
│    - RabbitMQ 配置 (来自步骤3)          │
└─────────────────────────────────────────┘

微服务请求配置流程
─────────────────────────────
    │
    ▼
┌─────────────────────────────────────────┐
│ 5. DataConfigRepositoryConfiguration    │
│    @Profile("dataConfig") 激活          │
│    创建 DataConfigEnvironmentRepository │
└─────────────────────────────────────────┘
    │
    ▼
┌─────────────────────────────────────────┐
│ 6. 微服务请求配置                        │
│    GET /{application}/{profile}/{label} │
│    例如: GET /eureka-server/dev         │
└─────────────────────────────────────────┘
    │
    ▼
┌─────────────────────────────────────────┐
│ 7. DataConfigEnvironmentRepository      │
│    .findOne(application, profile, label)│
│    从 config_param 表查询配置           │
│    【返回给微服务使用】                  │
└─────────────────────────────────────────┘
```

### 两张配置表的作用

| 表名 | 用途 | 加载方式 | 使用者 |
|------|------|----------|--------|
| `base_config_param` | Config Server **自身**的基础配置 | Bootstrap 阶段直接 JDBC 查询 | Config Server |
| `config_param` | 各微服务的配置 | 微服务通过 HTTP API 请求时查询 | 微服务客户端 |

### 阶段一：Config Server 自身启动

#### 1. bootstrap.properties 加载

```properties
server.port=${CONFIG_SERVER_PORT:19007}
spring.application.name=eureka-config-server
spring.profiles.active=dataConfig,dev
spring.cloud.config.server.jdbc.sql=SELECT `key`, `value` from `config_param` where `application`=? and `profile`=?
```

**关键点**：
- `spring.profiles.active=dataConfig` 激活自定义配置仓库
- SQL 语句定义了查询 `config_param` 表的模板

#### 2. spring.factories 自动配置

```
org.springframework.cloud.bootstrap.BootstrapConfiguration=\
  cn.allcheer.springcloud.eureka_config_server.common.ConfigServicePropertySourceLocator
```

Spring Cloud Bootstrap 机制会扫描 `META-INF/spring.factories`，找到 `BootstrapConfiguration` 配置类并执行。

#### 3. ConfigServicePropertySourceLocator 执行

从 `base_config_param` 表加载 **Config Server 自身需要的基础配置**：

```java
public PropertySource<?> locate(Environment environment) {
    // 1. 从 application.properties 获取数据库连接信息
    String url = environment.getProperty("spring.datasource.url");
    String userName = environment.getProperty("spring.datasource.username");
    String pwd = environment.getProperty("spring.datasource.password");

    // 2. 直接 JDBC 查询 base_config_param 表
    try (Connection connection = DriverManager.getConnection(url, userName, pwd);
         Statement statement = connection.createStatement();
         ResultSet resultSet = statement.executeQuery("SELECT `key`,`value` FROM `base_config_param`")) {

        while (resultSet.next()) {
            stringMap.put(resultSet.getString("key"), resultSet.getString("value"));
        }
    }

    // 3. 返回 PropertySource，合并到 Spring Environment
    return new MapPropertySource("baseConfig", objectMap);
}
```

**加载的配置项**（Config Server 自身使用）：
- `spring.rabbitmq.host`
- `spring.rabbitmq.port`
- `spring.rabbitmq.username`
- `spring.rabbitmq.password`

### 阶段二：微服务请求配置

#### 4. DataConfigRepositoryConfiguration 配置类

```java
@Configuration
@Profile({"dataConfig"})  // 仅当 dataConfig profile 激活时生效
public class DataConfigRepositoryConfiguration {

    @Bean
    public EnvironmentRepository dataConfigEnvironmentRepository(
            JdbcTemplate jdbcTemplate,
            JdbcEnvironmentProperties environmentProperties) {
        return new DataConfigEnvironmentRepository(jdbcTemplate, environmentProperties);
    }
}
```

#### 5. DataConfigEnvironmentRepository 核心逻辑

```java
public Environment findOne(String application, String profile, String label) {
    // 1. 处理 profile 默认值和组合
    if (!StringUtils.hasText(profile)) {
        profile = "default";
    }
    if (!profile.startsWith("default")) {
        profile = "default," + profile;  // 例如: "default,dev"
    }

    // 2. 处理 application 组合
    if (!config.startsWith("application")) {
        config = "application," + config;  // 例如: "application,eureka-server"
    }

    // 3. 反转优先级（后加载的覆盖前面的）
    Collections.reverse(applications);  // ["eureka-server", "application"]
    Collections.reverse(envs);          // ["dev", "default"]

    // 4. 按优先级查询 config_param 表
    for (String app : applications) {
        for (String env : envs) {
            Map<String, String> next = jdbc.query(this.sql, this.extractor, app, env);
            if (!next.isEmpty()) {
                environment.add(new PropertySource(app + "-" + env, next));
            }
        }
    }
    return environment;
}
```

### 配置优先级规则

假设请求 `GET /eureka-server/dev`：

```
查询顺序（后查询的优先级更高）：
─────────────────────────────────────────────────────
1. application-default    (最低优先级)
2. application-dev
3. eureka-server-default
4. eureka-server-dev      (最高优先级)
─────────────────────────────────────────────────────
```

**优先级**：`eureka-server-dev` > `eureka-server-default` > `application-dev` > `application-default`

### 数据库表结构

```sql
-- 基础配置表（Config Server 自身 Bootstrap 阶段加载）
-- 用于 Config Server 获取 RabbitMQ 等基础配置
CREATE TABLE base_config_param (
    `key` VARCHAR(100),
    `value` VARCHAR(500)
);

-- 示例数据
INSERT INTO base_config_param VALUES
('spring.rabbitmq.host', 'localhost'),
('spring.rabbitmq.port', '5672'),
('spring.rabbitmq.username', 'guest'),
('spring.rabbitmq.password', 'guest');

-- 应用配置表（微服务通过 HTTP API 获取）
-- 各微服务请求 GET /{application}/{profile} 时查询此表
CREATE TABLE config_param (
    `application` VARCHAR(100),  -- 应用名，如 'eureka-server'
    `profile` VARCHAR(50),       -- 环境，如 'dev', 'default'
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

### 客户端请求示例

```bash
# 获取 eureka-server 在 dev 环境的配置
curl http://localhost:19007/eureka-server/dev

# 响应格式
{
  "name": "eureka-server",
  "profiles": ["default", "dev"],
  "propertySources": [
    {
      "name": "eureka-server-dev",
      "source": { "server.port": "19000", ... }
    },
    {
      "name": "eureka-server-default",
      "source": { ... }
    },
    {
      "name": "application-dev",
      "source": { ... }
    },
    {
      "name": "application-default",
      "source": { "spring.boot.admin.client.url": "http://localhost:18000", ... }
    }
  ]
}
```

## 配置分层设计

| 阶段 | 组件 | 数据源 | 作用 | 使用者 |
|------|------|--------|------|--------|
| Bootstrap | `ConfigServicePropertySourceLocator` | `base_config_param` | 加载 Config Server 自身配置 | Config Server |
| Runtime | `DataConfigEnvironmentRepository` | `config_param` | 按应用/环境查询配置 | 微服务客户端 |

**配置分层**：
1. **基础配置层**（`base_config_param`）：Config Server 自身需要的配置（RabbitMQ 等）
2. **应用配置层**（`config_param`）：各微服务通过 HTTP API 获取的配置

## 环境变量配置

| 环境变量 | 默认值 | 说明 |
|----------|--------|------|
| `CONFIG_SERVER_PORT` | `19007` | 配置中心端口 |
| `DB_HOST` | `127.0.0.1` | 数据库主机 |
| `DB_PORT` | `3306` | 数据库端口 |
| `DB_NAME` | `spring_cloud_eureka_config_server` | 数据库名 |
| `DB_USERNAME` | `root` | 数据库用户名 |
| `DB_PASSWORD` | `test` | 数据库密码 |

## 核心类说明

| 类名 | 位置 | 作用 |
|------|------|------|
| `ConfigServicePropertySourceLocator` | `common/` | Bootstrap 阶段从 `base_config_param` 加载 Config Server 自身配置 |
| `DataConfigEnvironmentRepository` | `common/` | 运行时从 `config_param` 查询配置，返回给微服务 |
| `DataConfigRepositoryConfiguration` | `config/` | 配置类，创建 EnvironmentRepository Bean |

## 注意事项

1. **Config Server 不注册到 Eureka**：作为基础设施，独立运行
2. **Bootstrap 依赖**：Spring Boot 3.x 需要添加 `spring-cloud-starter-bootstrap` 依赖
3. **启动顺序**：Config Server 需要在其他微服务之前启动

## 作者

lihui