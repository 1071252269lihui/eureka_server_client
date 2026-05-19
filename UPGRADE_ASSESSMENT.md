# Spring Boot & Spring Cloud 升级影响评估报告

**当前版本**: Spring Boot 2.0.4.RELEASE + Spring Cloud Finchley.SR1
**评估日期**: 2026-05-19

---

## 一、版本对应关系

### 当前版本 (2018年)

| 组件 | 版本 | 发布时间 | 状态 |
|------|------|----------|------|
| Spring Boot | 2.0.4.RELEASE | 2018-07 | 已停止维护 |
| Spring Cloud | Finchley.SR1 | 2018-08 | 已停止维护 |
| Java | 8 | - | LTS |

### 推荐升级路径

| 升级方案 | Spring Boot | Spring Cloud | Java | 工作量 |
|----------|-------------|--------------|------|--------|
| **保守方案** | 2.7.18 | 2021.0.8 (Jubilee) | 8/11 | 中等 |
| **推荐方案** | 3.2.x | 2023.0.x (Moorgate) | 17+ | 较大 |
| **最新方案** | 3.5.x | 2024.0.x | 17/21 | 较大 |

---

## 二、重大变更影响分析

### 2.1 Spring Boot 2.x → 3.x 核心变更

#### [BREAK-001] Java 版本要求
- **当前**: Java 8
- **升级后**: Java 17+ (最低要求)
- **影响**: 需要升级 JDK 和部署环境
- **工作量**: 低（仅需环境升级）

#### [BREAK-002] javax → jakarta 命名空间变更
- **影响范围**: 所有使用 Java EE API 的代码
- **主要变更**:
  ```java
  // 之前
  import javax.servlet.*;
  import javax.validation.*;
  import javax.persistence.*;

  // 之后
  import jakarta.servlet.*;
  import jakarta.validation.*;
  import jakarta.persistence.*;
  ```
- **本项目影响**:
  - `CustomTokenFilter.java` 使用 `javax.servlet.http.HttpServletRequest`
  - 需要修改所有 import 语句
- **工作量**: 中等（全局替换即可）

#### [BREAK-003] Spring Boot 配置变更
- **废弃配置**: 部分配置属性已移除或重命名
- **新增特性**:
  - 原生编译支持 (GraalVM)
  - 可观测性改进 (Micrometer Tracing)
  - HTTP 客户端改进

---

### 2.2 Netflix 组件状态

| 组件 | 当前状态 | Spring Cloud 2023.x | 替代方案 |
|------|----------|---------------------|----------|
| **Eureka** | ✅ 维护中 | ✅ 支持 | 无需替换 |
| **Zuul 1.x** | ❌ 停止维护 | ❌ 已移除 | Spring Cloud Gateway |
| **Ribbon** | ❌ 停止维护 | ❌ 已移除 | Spring Cloud LoadBalancer |
| **Hystrix** | ❌ 停止维护 | ❌ 已移除 | Resilience4j |

**重要**: Spring Cloud Netflix 当前仅维护 Eureka，其他组件已完全移除。

---

## 三、各模块升级影响详细分析

### 3.1 eureka_server (服务注册中心)

| 影响项 | 说明 | 工作量 |
|--------|------|--------|
| 依赖升级 | `spring-cloud-starter-netflix-eureka-server` 兼容 | 低 |
| 配置变更 | Actuator 端点配置可能需要调整 | 低 |
| Java 17 | 无代码变更，仅需环境升级 | 低 |

**结论**: ✅ 升级影响小，可直接升级

---

### 3.2 eureka_config_server (配置中心)

| 影响项 | 说明 | 工作量 |
|--------|------|--------|
| 依赖升级 | `spring-cloud-config-server` 兼容 | 低 |
| JDBC 配置 | 数据源配置格式可能有变化 | 低 |
| MySQL 驱动 | `mysql-connector-java` → `com.mysql:mysql-connector-j` | 低 |

**结论**: ✅ 升级影响小，需更新 MySQL 驱动坐标

---

### 3.3 eureka_zuul (API 网关) ⚠️ 重大变更

| 影响项 | 说明 | 工作量 |
|--------|------|--------|
| **Zuul 移除** | `spring-cloud-starter-netflix-zuul` 不再可用 | **高** |
| **迁移到 Gateway** | 需要重写网关配置和过滤器 | **高** |
| 过滤器重写 | `ZuulFilter` → `GatewayFilter` | 高 |
| 配置重写 | `zuul.routes.*` → `spring.cloud.gateway.routes.*` | 中 |

#### Zuul → Spring Cloud Gateway 迁移示例

**原配置 (Zuul)**:
```properties
zuul.routes.feign.path=/feign/**
zuul.routes.feign.serviceId=eureka-feign-consumer
```

**新配置 (Gateway)**:
```yaml
spring:
  cloud:
    gateway:
      routes:
        - id: feign
          uri: lb://eureka-feign-consumer
          predicates:
            - Path=/feign/**
```

**过滤器迁移**:
```java
// Zuul Filter (旧)
public class CustomTokenFilter extends ZuulFilter {
    @Override
    public String filterType() { return "pre"; }
    // ...
}

// Gateway Filter (新)
@Component
public class TokenGatewayFilterFactory extends AbstractGatewayFilterFactory<TokenConfig> {
    @Override
    public GatewayFilter apply(TokenConfig config) {
        return (exchange, chain) -> {
            // 使用 WebFlux 响应式编程
        };
    }
}
```

**结论**: ⚠️ 需要完全重写，工作量较大

---

### 3.4 eureka_ribbon_consumer (Ribbon 消费者) ⚠️ 重大变更

| 影响项 | 说明 | 工作量 |
|--------|------|--------|
| **Ribbon 移除** | `spring-cloud-starter-netflix-ribbon` 不再可用 | **高** |
| **迁移到 LoadBalancer** | 使用 Spring Cloud LoadBalancer | 中 |
| RestTemplate | `@LoadBalanced` 注解仍然支持 | 低 |
| **Hystrix 移除** | 需要迁移到 Resilience4j | **高** |

#### Ribbon → LoadBalancer 迁移

**依赖变更**:
```xml
<!-- 移除 -->
<dependency>
    <groupId>org.springframework.cloud</groupId>
    <artifactId>spring-cloud-starter-netflix-ribbon</artifactId>
</dependency>

<!-- 添加 -->
<dependency>
    <groupId>org.springframework.cloud</groupId>
    <artifactId>spring-cloud-starter-loadbalancer</artifactId>
</dependency>
```

**代码变更**: `@LoadBalanced RestTemplate` 无需修改，自动兼容

**结论**: ⚠️ Ribbon 迁移简单，但 Hystrix 需要重写

---

### 3.5 eureka_feign_consumer (Feign 消费者) ⚠️ 重大变更

| 影响项 | 说明 | 工作量 |
|--------|------|--------|
| OpenFeign | `spring-cloud-starter-openfeign` 兼容 | 低 |
| **Hystrix 移除** | 需要迁移到 Resilience4j | **高** |
| 回退机制 | 需要重新实现熔断逻辑 | 高 |

#### Hystrix → Resilience4j 迁移

**依赖变更**:
```xml
<!-- 移除 -->
<dependency>
    <groupId>org.springframework.cloud</groupId>
    <artifactId>spring-cloud-starter-netflix-hystrix</artifactId>
</dependency>

<!-- 添加 -->
<dependency>
    <groupId>io.github.resilience4j</groupId>
    <artifactId>resilience4j-spring-boot3</artifactId>
</dependency>
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-aop</artifactId>
</dependency>
```

**代码变更**:
```java
// Hystrix (旧)
@HystrixCommand(fallbackMethod = "fallback")
public String call() { ... }

// Resilience4j (新)
@CircuitBreaker(name = "service", fallbackMethod = "fallback")
public String call() { ... }
```

**Feign 集成 Resilience4j**:
```yaml
# application.yml
resilience4j:
  circuitbreaker:
    instances:
      service:
        slidingWindowSize: 10
        failureRateThreshold: 50
```

**结论**: ⚠️ 需要重写熔断逻辑

---

### 3.6 eureka_client_one / eureka_client_two / eureka_client (服务提供者)

| 影响项 | 说明 | 工作量 |
|--------|------|--------|
| Eureka Client | 兼容，无需修改 | 低 |
| Java 17 | 无代码变更 | 低 |
| 配置格式 | 可能需要微调 | 低 |

**结论**: ✅ 升级影响最小

---

### 3.7 eureka_admin_server (监控服务)

| 影响项 | 说明 | 工作量 |
|--------|------|--------|
| Spring Boot Admin | 需要升级到 3.x 版本 | 中 |
| 配置变更 | 可能需要调整 | 低 |

**结论**: ✅ 升级影响较小

---

## 四、升级方案推荐

### 方案一：保守升级 (Spring Boot 2.7.x)

**优点**:
- 变更最小，风险最低
- Java 8 仍然支持
- Netflix 组件仍然可用（已标记维护模式）

**缺点**:
- 仍使用已弃用的组件
- 安全漏洞未完全修复
- 未来仍需再次升级

**适用场景**: 短期内快速修复安全问题，暂不重构

---

### 方案二：完整升级 (Spring Boot 3.2+) ⭐ 推荐

**优点**:
- 长期支持版本
- 彻底解决安全问题
- 使用现代化组件架构

**缺点**:
- 需要重写 Zuul/Hystrix 相关代码
- 需要 Java 17 环境
- 工作量较大

**工作量估算**:

| 模块 | 预估工时 |
|------|----------|
| 环境准备 (Java 17) | 0.5 天 |
| eureka_server | 0.5 天 |
| eureka_config_server | 0.5 天 |
| eureka_client_* | 0.5 天 |
| eureka_zuul → Gateway | 2-3 天 |
| eureka_ribbon_consumer | 1-2 天 |
| eureka_feign_consumer | 1-2 天 |
| eureka_admin_server | 0.5 天 |
| 测试验证 | 2 天 |
| **总计** | **8-12 天** |

---

## 五、升级步骤建议

### 阶段一：准备工作
1. 升级开发环境到 Java 17
2. 创建新的 Git 分支
3. 备份当前代码

### 阶段二：基础组件升级
1. 升级父 pom 版本
2. 升级 eureka_server
3. 升级 eureka_config_server
4. 升级 eureka_client_*

### 阶段三：Netflix 组件迁移
1. Zuul → Spring Cloud Gateway
2. Ribbon → Spring Cloud LoadBalancer
3. Hystrix → Resilience4j

### 阶段四：测试验证
1. 单元测试
2. 集成测试
3. 性能测试

---

## 六、风险与建议

### 主要风险

| 风险 | 等级 | 缓解措施 |
|------|------|----------|
| Zuul 迁移复杂 | 高 | 提前学习 Gateway，准备充足时间 |
| Hystrix 迁移复杂 | 高 | 参考 Resilience4j 官方文档 |
| 配置兼容性 | 中 | 使用 properties-migrator 工具 |
| 第三方依赖不兼容 | 中 | 提前检查所有依赖版本 |

### 建议

1. **优先级**: 先升级核心服务 (Eureka Server)，再迁移网关和消费者
2. **测试**: 每个模块升级后立即测试，避免问题累积
3. **文档**: 记录所有配置变更，便于回滚
4. **备份**: 保留原分支，确保可回退

---

## 七、结论

升级到 Spring Boot 3.x + Spring Cloud 2023.x 是**必要且值得的**，虽然需要重写部分代码（主要是 Zuul 和 Hystrix），但可以获得：

- ✅ 长期支持和安全更新
- ✅ 现代化的响应式架构
- ✅ 更好的性能和可观测性
- ✅ 消除已知安全漏洞

**建议**: 如果项目有长期维护计划，应选择**方案二（完整升级）**。如果只是短期修复，可考虑**方案一（保守升级）**作为过渡。

---

**Sources**:
- [Spring Cloud Netflix GitHub](https://github.com/spring-cloud/spring-cloud-netflix)
- [Spring Cloud Gateway Reference](https://docs.spring.io/spring-cloud-gateway/reference/)
- [Spring Boot 3.5 Documentation](https://docs.spring.io/spring-boot/3.5/)