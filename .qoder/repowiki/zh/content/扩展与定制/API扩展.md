# API扩展

<cite>
**本文引用的文件**
- [KeyAgreeApplication.java](file://src/main/java/com/keyagree/KeyAgreeApplication.java)
- [application.yml](file://src/main/resources/application.yml)
- [CryptoConfig.java](file://src/main/java/com/keyagree/config/CryptoConfig.java)
- [InitiatorController.java](file://src/main/java/com/keyagree/controller/InitiatorController.java)
- [ResponderController.java](file://src/main/java/com/keyagree/controller/ResponderController.java)
- [SessionController.java](file://src/main/java/com/keyagree/controller/SessionController.java)
- [Step1Request.java](file://src/main/java/com/keyagree/dto/Step1Request.java)
- [Step1Response.java](file://src/main/java/com/keyagree/dto/Step1Response.java)
- [EncryptRequest.java](file://src/main/java/com/keyagree/dto/EncryptRequest.java)
- [EncryptResponse.java](file://src/main/java/com/keyagree/dto/EncryptResponse.java)
- [CryptoService.java](file://src/main/java/com/keyagree/service/CryptoService.java)
- [SessionService.java](file://src/main/java/com/keyagree/service/SessionService.java)
- [Session.java](file://src/main/java/com/keyagree/model/Session.java)
- [GlobalExceptionHandler.java](file://src/main/java/com/keyagree/exception/GlobalExceptionHandler.java)
- [test-api.http](file://test-api.http)
</cite>

## 目录
1. [简介](#简介)
2. [项目结构](#项目结构)
3. [核心组件](#核心组件)
4. [架构总览](#架构总览)
5. [详细组件分析](#详细组件分析)
6. [依赖分析](#依赖分析)
7. [性能考量](#性能考量)
8. [故障排查指南](#故障排查指南)
9. [结论](#结论)
10. [附录](#附录)

## 简介
本指南面向开发者，提供在现有密钥协商系统上进行API扩展的完整方法论与实操路径。内容涵盖：
- 控制器层扩展模式与路由映射
- 请求/响应数据传输对象（DTO）设计规范
- 参数验证、错误处理与统一返回格式
- 从控制器到服务层再到数据传输对象的完整调用链
- API版本管理策略与向后兼容性保障
- 安全、性能优化与监控集成最佳实践

## 项目结构
系统采用分层架构：控制器层负责HTTP路由与请求响应；服务层封装业务逻辑与加密操作；模型层承载会话状态；配置层提供密码学参数；全局异常处理器统一错误返回。

```mermaid
graph TB
subgraph "应用入口"
A["KeyAgreeApplication.java"]
end
subgraph "配置"
C1["application.yml"]
C2["CryptoConfig.java"]
end
subgraph "控制器层"
K1["InitiatorController.java"]
K2["ResponderController.java"]
K3["SessionController.java"]
end
subgraph "服务层"
S1["CryptoService.java"]
S2["SessionService.java"]
end
subgraph "模型与异常"
M1["Session.java"]
E1["GlobalExceptionHandler.java"]
end
subgraph "资源"
R1["test-api.http"]
end
A --> C1
A --> K1
A --> K2
A --> K3
K1 --> S1
K1 --> S2
K2 --> S1
K2 --> S2
K3 --> S1
K3 --> S2
S2 --> M1
S1 --> C2
E1 --> K1
E1 --> K2
E1 --> K3
R1 --> K1
R1 --> K2
R1 --> K3
```

图表来源
- [KeyAgreeApplication.java:1-13](file://src/main/java/com/keyagree/KeyAgreeApplication.java#L1-L13)
- [application.yml:1-42](file://src/main/resources/application.yml#L1-L42)
- [CryptoConfig.java:1-32](file://src/main/java/com/keyagree/config/CryptoConfig.java#L1-L32)
- [InitiatorController.java:1-242](file://src/main/java/com/keyagree/controller/InitiatorController.java#L1-L242)
- [ResponderController.java:1-178](file://src/main/java/com/keyagree/controller/ResponderController.java#L1-L178)
- [SessionController.java:1-158](file://src/main/java/com/keyagree/controller/SessionController.java#L1-L158)
- [CryptoService.java:1-190](file://src/main/java/com/keyagree/service/CryptoService.java#L1-L190)
- [SessionService.java:1-141](file://src/main/java/com/keyagree/service/SessionService.java#L1-L141)
- [Session.java:1-80](file://src/main/java/com/keyagree/model/Session.java#L1-L80)
- [GlobalExceptionHandler.java:1-65](file://src/main/java/com/keyagree/exception/GlobalExceptionHandler.java#L1-L65)
- [test-api.http:1-138](file://test-api.http#L1-L138)

章节来源
- [KeyAgreeApplication.java:1-13](file://src/main/java/com/keyagree/KeyAgreeApplication.java#L1-L13)
- [application.yml:1-42](file://src/main/resources/application.yml#L1-L42)

## 核心组件
- 控制器层：提供REST端点，负责接收请求、参数校验、调用服务层、组装响应。
- 服务层：封装加密、签名、会话管理、密钥派生等核心业务。
- DTO层：定义请求/响应的数据结构，配合校验注解确保输入合法性。
- 异常处理：统一捕获业务异常与参数校验异常，返回标准化错误响应。
- 配置层：集中管理密码学参数与外部连接配置。

章节来源
- [InitiatorController.java:1-242](file://src/main/java/com/keyagree/controller/InitiatorController.java#L1-L242)
- [ResponderController.java:1-178](file://src/main/java/com/keyagree/controller/ResponderController.java#L1-L178)
- [SessionController.java:1-158](file://src/main/java/com/keyagree/controller/SessionController.java#L1-L158)
- [CryptoService.java:1-190](file://src/main/java/com/keyagree/service/CryptoService.java#L1-L190)
- [SessionService.java:1-141](file://src/main/java/com/keyagree/service/SessionService.java#L1-L141)
- [GlobalExceptionHandler.java:1-65](file://src/main/java/com/keyagree/exception/GlobalExceptionHandler.java#L1-L65)
- [CryptoConfig.java:1-32](file://src/main/java/com/keyagree/config/CryptoConfig.java#L1-L32)

## 架构总览
系统通过控制器暴露API，服务层执行密码学与会话管理，Redis存储会话状态，全局异常处理器统一返回错误信息。

```mermaid
graph TB
Client["客户端"] --> Ctrl["控制器层<br/>Initiator/Responder/Session"]
Ctrl --> Valid["参数校验<br/>@Valid/@NotBlank"]
Ctrl --> Svc["服务层<br/>CryptoService/SessionService"]
Svc --> Model["模型层<br/>Session"]
Svc --> Redis["Redis 存储"]
Ctrl --> Resp["响应构建<br/>DTO"]
Ctrl --> Err["全局异常处理器<br/>ErrorResponse"]
Svc --> Conf["配置<br/>CryptoConfig"]
```

图表来源
- [InitiatorController.java:35-87](file://src/main/java/com/keyagree/controller/InitiatorController.java#L35-L87)
- [SessionController.java:29-86](file://src/main/java/com/keyagree/controller/SessionController.java#L29-L86)
- [CryptoService.java:98-109](file://src/main/java/com/keyagree/service/CryptoService.java#L98-L109)
- [SessionService.java:27-37](file://src/main/java/com/keyagree/service/SessionService.java#L27-L37)
- [GlobalExceptionHandler.java:19-30](file://src/main/java/com/keyagree/exception/GlobalExceptionHandler.java#L19-L30)
- [CryptoConfig.java:12-30](file://src/main/java/com/keyagree/config/CryptoConfig.java#L12-L30)

## 详细组件分析

### 控制器层扩展模式与路由映射
- 新增控制器：创建新类，标注@RestController与@RequestMapping定义命名空间，注入所需服务。
- 路由映射：使用@PostMapping/@GetMapping等映射HTTP方法，路径遵循“/api/{role}/{step}”风格，保持与现有控制器一致。
- 参数校验：在方法参数上使用@Valid与字段级校验注解，确保输入合法。
- 错误处理：捕获业务异常并抛出统一异常类型，交由全局异常处理器返回标准错误响应。

章节来源
- [InitiatorController.java:20-23](file://src/main/java/com/keyagree/controller/InitiatorController.java#L20-L23)
- [SessionController.java:18-21](file://src/main/java/com/keyagree/controller/SessionController.java#L18-L21)
- [test-api.http:12-138](file://test-api.http#L12-L138)

### 数据传输对象（DTO）设计规范
- 请求DTO：使用@Data，字段标注@NotBlank等校验注解；嵌套Payload类时保持清晰层级。
- 响应DTO：使用@Data/@Builder，字段覆盖必要输出；避免直接暴露敏感数据。
- 编解码约定：二进制数据统一使用Base64字符串表示，便于HTTP传输与日志记录。

章节来源
- [Step1Request.java:1-34](file://src/main/java/com/keyagree/dto/Step1Request.java#L1-L34)
- [Step1Response.java:1-32](file://src/main/java/com/keyagree/dto/Step1Response.java#L1-L32)
- [EncryptRequest.java:1-17](file://src/main/java/com/keyagree/dto/EncryptRequest.java#L1-L17)
- [EncryptResponse.java:1-22](file://src/main/java/com/keyagree/dto/EncryptResponse.java#L1-L22)

### 从控制器到服务层的调用链
以“发起协商步骤1”为例，展示典型调用链：

```mermaid
sequenceDiagram
participant Client as "客户端"
participant Ctrl as "InitiatorController"
participant Crypto as "CryptoService"
participant Cert as "CertificateService"
participant Sess as "SessionService"
Client->>Ctrl : "POST /api/initiator/step1"
Ctrl->>Crypto : "generateNonce()/generateSessionId()"
Ctrl->>Crypto : "hashPayload()/sign()"
Ctrl->>Cert : "getInitiatorPrivateKey()/getInitiatorCertificateBase64()"
Ctrl->>Sess : "saveSession(Session)"
Ctrl-->>Client : "Step1Response"
```

图表来源
- [InitiatorController.java:35-87](file://src/main/java/com/keyagree/controller/InitiatorController.java#L35-L87)
- [CryptoService.java:40-51](file://src/main/java/com/keyagree/service/CryptoService.java#L40-L51)
- [SessionService.java:27-37](file://src/main/java/com/keyagree/service/SessionService.java#L27-L37)

### 参数验证与错误处理
- 参数验证：在控制器方法参数上使用@Valid，结合DTO字段注解实现强约束。
- 业务异常：自定义KeyAgreementException，枚举化错误码，便于前端识别与国际化。
- 统一错误响应：GlobalExceptionHandler将业务异常与校验异常转换为统一的ErrorResponse结构，包含时间戳、错误码与消息。

章节来源
- [GlobalExceptionHandler.java:19-63](file://src/main/java/com/keyagree/exception/GlobalExceptionHandler.java#L19-L63)
- [SessionController.java:96-100](file://src/main/java/com/keyagree/controller/SessionController.java#L96-L100)

### 返回值格式化与日志
- 响应统一：所有响应通过DTO构建，避免直接返回原始对象。
- 日志规范：在关键步骤记录sessionId与状态，便于问题定位与审计。

章节来源
- [SessionController.java:71-76](file://src/main/java/com/keyagree/controller/SessionController.java#L71-L76)
- [InitiatorController.java:37-81](file://src/main/java/com/keyagree/controller/InitiatorController.java#L37-L81)

### 扩展现有API功能示例（新增“查询会话状态”）
目标：在SessionController中新增GET端点，返回当前会话状态与基本信息。

步骤
1) 在SessionController中新增方法，使用@GetMapping映射路径“/status/{sessionId}”，参数使用@PathVariable。
2) 方法内调用SessionService.validateAndGetSession获取会话，再封装为新的Response DTO。
3) 对于可能的异常，沿用现有异常处理机制，保持一致性。
4) 在application.yml中可按需增加超时与限流配置（见“性能考量”）。

章节来源
- [SessionController.java:145-156](file://src/main/java/com/keyagree/controller/SessionController.java#L145-L156)
- [SessionService.java:108-124](file://src/main/java/com/keyagree/service/SessionService.java#L108-L124)

### API版本管理与向后兼容
- 版本策略：在URL中加入版本前缀，如“/api/v1/initiator/step1”，未来演进时新增“/api/v2”而不破坏旧客户端。
- 向后兼容：新增字段默认nullable，变更字段保持语义不变；对不支持新字段的客户端仍能正常工作。
- 配置迁移：通过application.yml中的key-agreement.crypto.*参数控制行为，避免硬编码。

章节来源
- [application.yml:19-24](file://src/main/resources/application.yml#L19-L24)
- [CryptoConfig.java:12-30](file://src/main/java/com/keyagree/config/CryptoConfig.java#L12-L30)

### 安全考虑
- 证书与签名：使用证书服务验证对端身份，签名验证确保数据完整性。
- 时效与防重放：时间戳校验与会话ID集合用于防重放；序列号递增防止消息重放。
- 敏感数据擦除：会话关闭后清理敏感字段，降低泄露风险。

章节来源
- [SessionController.java:36-38](file://src/main/java/com/keyagree/controller/SessionController.java#L36-L38)
- [SessionService.java:94-103](file://src/main/java/com/keyagree/service/SessionService.java#L94-L103)
- [Session.java:61-78](file://src/main/java/com/keyagree/model/Session.java#L61-L78)

### 性能优化与监控集成
- Redis优化：合理设置TTL与连接池参数，避免内存泄漏；对高频读写场景启用事务或流水线。
- 加密性能：批量处理时复用Cipher实例，减少初始化开销；对称加密参数（IV、AAD）尽量复用。
- 监控建议：接入指标采集（如Prometheus），记录端点耗时、错误率与会话活跃度；对异常进行告警。

章节来源
- [application.yml:8-18](file://src/main/resources/application.yml#L8-L18)
- [CryptoService.java:137-153](file://src/main/java/com/keyagree/service/CryptoService.java#L137-L153)

## 依赖分析
控制器依赖服务层，服务层依赖配置与外部存储；异常处理器横切所有控制器。

```mermaid
graph LR
Ctrl1["InitiatorController"] --> Svc1["CryptoService"]
Ctrl1 --> Svc2["SessionService"]
Ctrl2["ResponderController"] --> Svc1
Ctrl2 --> Svc2
Ctrl3["SessionController"] --> Svc1
Ctrl3 --> Svc2
Svc2 --> Model["Session"]
Svc1 --> Conf["CryptoConfig"]
Err["GlobalExceptionHandler"] -.-> Ctrl1
Err -.-> Ctrl2
Err -.-> Ctrl3
```

图表来源
- [InitiatorController.java:25-29](file://src/main/java/com/keyagree/controller/InitiatorController.java#L25-L29)
- [ResponderController.java:24-27](file://src/main/java/com/keyagree/controller/ResponderController.java#L24-L27)
- [SessionController.java:23-24](file://src/main/java/com/keyagree/controller/SessionController.java#L23-L24)
- [CryptoService.java:23](file://src/main/java/com/keyagree/service/CryptoService.java#L23)
- [SessionService.java:18-19](file://src/main/java/com/keyagree/service/SessionService.java#L18-L19)
- [GlobalExceptionHandler.java:19-30](file://src/main/java/com/keyagree/exception/GlobalExceptionHandler.java#L19-L30)

## 性能考量
- 会话生命周期：合理设置会话TTL与清理策略，避免Redis长期占用。
- 加解密批处理：对多条消息进行批量处理时，注意IV与AAD的一致性与唯一性。
- 线程安全：加密与签名操作基于JCA Provider，注意并发下的状态管理与资源释放。

章节来源
- [CryptoConfig.java:24-30](file://src/main/java/com/keyagree/config/CryptoConfig.java#L24-L30)
- [SessionService.java:76-89](file://src/main/java/com/keyagree/service/SessionService.java#L76-L89)

## 故障排查指南
- 参数校验失败：检查DTO字段注解与请求体JSON结构，查看全局异常返回的错误详情。
- 会话不存在或已过期：确认sessionId正确且未被关闭；检查时间戳是否在允许范围内。
- 加密/解密失败：核对Base64编码、IV长度与AAD构造；确认密钥与标签长度符合预期。
- Redis连接异常：检查application.yml中的Redis配置与网络连通性。

章节来源
- [GlobalExceptionHandler.java:32-50](file://src/main/java/com/keyagree/exception/GlobalExceptionHandler.java#L32-L50)
- [SessionService.java:108-124](file://src/main/java/com/keyagree/service/SessionService.java#L108-L124)
- [SessionController.java:82-85](file://src/main/java/com/keyagree/controller/SessionController.java#L82-L85)
- [application.yml:8-18](file://src/main/resources/application.yml#L8-L18)

## 结论
通过遵循本文提供的扩展方法，开发者可以在不破坏现有功能的前提下，快速、安全地新增API端点。关键在于：严格的DTO设计、统一的参数校验与异常处理、清晰的控制器-服务层职责划分，以及完善的版本管理与安全策略。

## 附录
- 测试用例参考：使用test-api.http脚本可一键执行完整密钥协商流程，便于回归测试与联调。

章节来源
- [test-api.http:1-138](file://test-api.http#L1-L138)