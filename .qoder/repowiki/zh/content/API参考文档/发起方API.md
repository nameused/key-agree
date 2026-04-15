# 发起方API

<cite>
**本文引用的文件**
- [InitiatorController.java](file://src/main/java/com/keyagree/controller/InitiatorController.java)
- [Step1Response.java](file://src/main/java/com/keyagree/dto/Step1Response.java)
- [Step3Request.java](file://src/main/java/com/keyagree/dto/Step3Request.java)
- [Step3Response.java](file://src/main/java/com/keyagree/dto/Step3Response.java)
- [Step4Request.java](file://src/main/java/com/keyagree/dto/Step4Request.java)
- [Step4Response.java](file://src/main/java/com/keyagree/dto/Step4Response.java)
- [CryptoService.java](file://src/main/java/com/keyagree/service/CryptoService.java)
- [SessionService.java](file://src/main/java/com/keyagree/service/SessionService.java)
- [CertificateService.java](file://src/main/java/com/keyagree/service/CertificateService.java)
- [HKDFUtil.java](file://src/main/java/com/keyagree/util/HKDFUtil.java)
- [Session.java](file://src/main/java/com/keyagree/model/Session.java)
- [KeyAgreementException.java](file://src/main/java/com/keyagree/exception/KeyAgreementException.java)
- [CryptoConfig.java](file://src/main/java/com/keyagree/config/CryptoConfig.java)
- [application.yml](file://src/main/resources/application.yml)
- [test-api.http](file://test-api.http)
</cite>

## 目录
1. [简介](#简介)
2. [项目结构](#项目结构)
3. [核心组件](#核心组件)
4. [架构总览](#架构总览)
5. [详细组件分析](#详细组件分析)
6. [依赖分析](#依赖分析)
7. [性能考虑](#性能考虑)
8. [故障排查指南](#故障排查指南)
9. [结论](#结论)
10. [附录](#附录)

## 简介
本文件为“发起方密钥协商API”的权威参考文档，覆盖以下端点：
- POST /api/initiator/step1：发起密钥协商
- POST /api/initiator/step3：验证响应并派生密钥
- POST /api/initiator/step4/confirm：发送密钥确认MAC
- POST /api/initiator/step4/verify：验证响应方的MAC确认

文档逐项说明每个端点的HTTP方法、URL模式、请求参数、响应数据结构、错误码与行为，并提供基于仓库实际实现的流程图与时序图，帮助开发者正确集成与排障。

## 项目结构
- 控制器层：InitiatorController 提供发起方密钥协商相关接口
- DTO 层：定义各步骤请求/响应的数据结构
- 服务层：CryptoService、SessionService、CertificateService 实现密码学操作、会话管理与证书校验
- 工具与模型：HKDFUtil 提供密钥派生；Session 定义会话状态与敏感数据清理
- 异常与配置：KeyAgreementException 定义错误码；CryptoConfig 与 application.yml 提供配置

```mermaid
graph TB
IC["InitiatorController<br/>发起方控制器"] --> CS["CryptoService<br/>密码服务"]
IC --> SS["SessionService<br/>会话服务"]
IC --> CertS["CertificateService<br/>证书服务"]
CS --> HKDF["HKDFUtil<br/>HKDF工具"]
SS --> Redis["RedisTemplate<br/>会话存储"]
IC --> DTO1["Step1Response"]
IC --> DTO3["Step3Request/Step3Response"]
IC --> DTO4["Step4Request/Step4Response"]
SS --> Model["Session<br/>会话模型"]
```

图表来源
- [InitiatorController.java:35-240](file://src/main/java/com/keyagree/controller/InitiatorController.java#L35-L240)
- [CryptoService.java:98-132](file://src/main/java/com/keyagree/service/CryptoService.java#L98-L132)
- [SessionService.java:27-124](file://src/main/java/com/keyagree/service/SessionService.java#L27-L124)
- [CertificateService.java:106-186](file://src/main/java/com/keyagree/service/CertificateService.java#L106-L186)
- [HKDFUtil.java:36-69](file://src/main/java/com/keyagree/util/HKDFUtil.java#L36-L69)
- [Session.java:12-55](file://src/main/java/com/keyagree/model/Session.java#L12-L55)

章节来源
- [application.yml:1-42](file://src/main/resources/application.yml#L1-L42)

## 核心组件
- 发起方控制器（InitiatorController）
  - 提供四步密钥协商的发起方接口
  - 依赖密码服务、证书服务、会话服务与配置
- 密码服务（CryptoService）
  - 提供随机数生成、签名/验签、哈希、HMAC、AES-GCM加解密、HKDF密钥派生等
- 会话服务（SessionService）
  - 基于Redis的会话持久化、状态校验、时效与序列号防重放
- 证书服务（CertificateService）
  - 加载JKS密钥库、提取公钥、证书有效性与链验证
- HKDF 工具（HKDFUtil）
  - 基于BC实现的HKDF派生，输出加密、MAC、IV三类密钥
- 会话模型（Session）
  - 保存Nonce、时间戳、密钥材料、状态、序列号、过期时间等

章节来源
- [InitiatorController.java:25-29](file://src/main/java/com/keyagree/controller/InitiatorController.java#L25-L29)
- [CryptoService.java:21-190](file://src/main/java/com/keyagree/service/CryptoService.java#L21-L190)
- [SessionService.java:16-141](file://src/main/java/com/keyagree/service/SessionService.java#L16-L141)
- [CertificateService.java:23-216](file://src/main/java/com/keyagree/service/CertificateService.java#L23-L216)
- [HKDFUtil.java:7-71](file://src/main/java/com/keyagree/util/HKDFUtil.java#L7-L71)
- [Session.java:8-80](file://src/main/java/com/keyagree/model/Session.java#L8-L80)

## 架构总览
发起方API在控制器内完成密钥协商的四个阶段，关键流程如下：
- 步骤1：生成参数、构造明文、签名、创建会话并返回
- 步骤3：验证证书与签名、绑定Nonce、校验时效、派生会话密钥
- 步骤4 confirm：计算并返回MAC_A
- 步骤4 verify：验证MAC_B，激活会话

```mermaid
sequenceDiagram
participant C as "客户端"
participant IC as "InitiatorController"
participant SS as "SessionService"
participant CertS as "CertificateService"
participant CS as "CryptoService"
Note over C,IC : 步骤1：发起协商
C->>IC : POST /api/initiator/step1
IC->>CS : 生成Nonce/SessionID
IC->>CertS : 获取发起方证书
IC->>CS : 对明文做哈希+签名
IC->>SS : 保存会话(INITIATED)
IC-->>C : 返回{cert,payload{nonce,timestamp,sessionId},signature}
Note over C,IC : 步骤3：验证响应并派生密钥
C->>IC : POST /api/initiator/step3 {cert,payload{nonceA,nonceB,timestamp,sessionId},signature}
IC->>CertS : 验证证书有效性
IC->>CS : 验证签名+哈希
IC->>SS : 校验会话存在且未过期
IC->>CS : HKDF派生密钥
IC->>SS : 更新会话(KEY_DERIVED)
IC-->>C : 返回{sessionId,status,message}
Note over C,IC : 步骤4 confirm：发送MAC_A
C->>IC : POST /api/initiator/step4/confirm {sessionId,mac,confirmId}
IC->>SS : 校验会话状态有效
IC->>CS : HMAC("confirm_A")
IC-->>C : 返回{sessionId,mac,confirmId,status,message}
Note over C,IC : 步骤4 verify：验证MAC_B并激活
C->>IC : POST /api/initiator/step4/verify {sessionId,mac,confirmId}
IC->>SS : 校验会话状态有效
IC->>CS : HMAC("confirm_B") 验证
IC->>SS : 更新会话(ACTIVE)
IC-->>C : 返回{sessionId,status,message}
```

图表来源
- [InitiatorController.java:35-240](file://src/main/java/com/keyagree/controller/InitiatorController.java#L35-L240)
- [SessionService.java:108-124](file://src/main/java/com/keyagree/service/SessionService.java#L108-L124)
- [CertificateService.java:165-186](file://src/main/java/com/keyagree/service/CertificateService.java#L165-L186)
- [CryptoService.java:114-132](file://src/main/java/com/keyagree/service/CryptoService.java#L114-L132)

## 详细组件分析

### 端点：POST /api/initiator/step1（发起密钥协商）
- 功能概述
  - 生成新鲜参数（Nonce_A、时间戳、SessionID），构造明文，使用发起方私钥签名，创建会话并返回
- HTTP 方法与路径
  - POST /api/initiator/step1
- 请求参数
  - 无请求体参数
- 响应数据结构
  - 字段：cert（发起方证书，Base64）、payload.nonce（Nonce_A，Base64）、payload.timestamp（时间戳）、payload.sessionId（会话ID）、signature（签名，Base64）
- 错误码
  - KEY_DERIVATION_FAILED（内部异常转译）
- 参数验证规则
  - 无请求体参数，无需校验
- 安全考虑
  - 使用RSA-SHA256签名保护消息完整性
  - 会话创建时设置过期时间，防止长期占用
- 常见错误处理
  - 生成参数或签名异常时抛出统一错误码
- JSON 示例
  - 请求：无请求体
  - 响应：见测试脚本中的步骤1响应示例

章节来源
- [InitiatorController.java:35-87](file://src/main/java/com/keyagree/controller/InitiatorController.java#L35-L87)
- [Step1Response.java:8-31](file://src/main/java/com/keyagree/dto/Step1Response.java#L8-L31)
- [KeyAgreementException.java:7-21](file://src/main/java/com/keyagree/exception/KeyAgreementException.java#L7-L21)
- [test-api.http:12-24](file://test-api.http#L12-L24)

### 端点：POST /api/initiator/step3（验证响应并派生密钥）
- 功能概述
  - 验证响应方证书与签名，校验Nonce_A绑定、时间戳时效，保存Nonce_B并派生会话密钥（加密、MAC、IV）
- HTTP 方法与路径
  - POST /api/initiator/step3
- 请求参数
  - cert（响应方证书，Base64，非空）
  - payload.nonceA（Nonce_A，Base64，非空）
  - payload.nonceB（Nonce_B，Base64，非空）
  - payload.timestamp（时间戳，long）
  - payload.sessionId（会话ID，非空）
  - signature（签名，Base64，非空）
- 响应数据结构
  - 字段：sessionId、status（如 KEY_DERIVED）、message
- 错误码
  - CERTIFICATE_INVALID、SIGNATURE_INVALID、NONCE_MISMATCH、TIMESTAMP_INVALID、KEY_DERIVATION_FAILED、SESSION_NOT_FOUND、SESSION_EXPIRED、SESSION_CLOSED
- 参数验证规则
  - 使用注解进行非空校验；服务层进一步校验会话状态与过期
- 安全考虑
  - 证书链与有效期校验；签名验证确保消息来源可信；Nonce绑定防止中间人篡改
- 常见错误处理
  - 证书无效、签名失败、Nonce不匹配、时间戳过期、会话不存在/已关闭、派生失败
- JSON 示例
  - 请求：见测试脚本中步骤3请求体
  - 响应：见测试脚本中步骤3响应体

章节来源
- [InitiatorController.java:93-165](file://src/main/java/com/keyagree/controller/InitiatorController.java#L93-L165)
- [Step3Request.java:7-37](file://src/main/java/com/keyagree/dto/Step3Request.java#L7-L37)
- [Step3Response.java:8-18](file://src/main/java/com/keyagree/dto/Step3Response.java#L8-L18)
- [SessionService.java:94-124](file://src/main/java/com/keyagree/service/SessionService.java#L94-L124)
- [CertificateService.java:165-186](file://src/main/java/com/keyagree/service/CertificateService.java#L165-L186)
- [CryptoService.java:98-109](file://src/main/java/com/keyagree/service/CryptoService.java#L98-L109)
- [test-api.http:59-71](file://test-api.http#L59-L71)

### 端点：POST /api/initiator/step4/confirm（发送密钥确认MAC）
- 功能概述
  - 计算并返回MAC_A = HMAC(K_mac, "confirm_A")，表示发起方已准备好确认
- HTTP 方法与路径
  - POST /api/initiator/step4/confirm
- 请求参数
  - sessionId（会话ID，非空）
  - mac（MAC值，Base64，非空）
  - confirmId（确认标识，可选）
- 响应数据结构
  - 字段：sessionId、mac（Base64）、confirmId、status（如 CONFIRM_SENT）、message
- 错误码
  - SESSION_NOT_FOUND、SESSION_EXPIRED、SESSION_CLOSED、MAC_VERIFICATION_FAILED
- 参数验证规则
  - 非空校验；会话状态需为 KEY_DERIVED 或 CONFIRMED
- 安全考虑
  - 使用派生的K_mac进行HMAC计算，避免直接暴露密钥
- 常见错误处理
  - 会话状态无效、会话不存在/已关闭、HMAC计算异常
- JSON 示例
  - 请求：见测试脚本中步骤4 confirm 请求体
  - 响应：见测试脚本中步骤4 confirm 响应体

章节来源
- [InitiatorController.java:170-202](file://src/main/java/com/keyagree/controller/InitiatorController.java#L170-L202)
- [Step4Request.java:7-19](file://src/main/java/com/keyagree/dto/Step4Request.java#L7-L19)
- [Step4Response.java:8-24](file://src/main/java/com/keyagree/dto/Step4Response.java#L8-L24)
- [SessionService.java:108-124](file://src/main/java/com/keyagree/service/SessionService.java#L108-L124)
- [CryptoService.java:114-124](file://src/main/java/com/keyagree/service/CryptoService.java#L114-L124)
- [test-api.http:76-83](file://test-api.http#L76-L83)

### 端点：POST /api/initiator/step4/verify（验证响应方的MAC确认）
- 功能概述
  - 验证响应方返回的MAC_B = HMAC(K_mac, "confirm_B")，通过后将会话状态置为 ACTIVE
- HTTP 方法与路径
  - POST /api/initiator/step4/verify
- 请求参数
  - sessionId（会话ID，非空）
  - mac（MAC值，Base64，非空）
  - confirmId（确认标识，可选）
- 响应数据结构
  - 字段：sessionId、status（如 ACTIVE）、message
- 错误码
  - MAC_VERIFICATION_FAILED、SESSION_NOT_FOUND、SESSION_EXPIRED、SESSION_CLOSED
- 参数验证规则
  - 非空校验；会话状态需有效
- 安全考虑
  - 使用HKDF派生的K_mac进行双端交叉确认，防止被动重放
- 常见错误处理
  - MAC校验失败、会话状态无效、会话不存在/已关闭
- JSON 示例
  - 请求：见测试脚本中步骤4 verify 请求体
  - 响应：见测试脚本中步骤4 verify 响应体

章节来源
- [InitiatorController.java:207-240](file://src/main/java/com/keyagree/controller/InitiatorController.java#L207-L240)
- [Step4Request.java:7-19](file://src/main/java/com/keyagree/dto/Step4Request.java#L7-L19)
- [Step4Response.java:8-24](file://src/main/java/com/keyagree/dto/Step4Response.java#L8-L24)
- [SessionService.java:108-124](file://src/main/java/com/keyagree/service/SessionService.java#L108-L124)
- [CryptoService.java:129-132](file://src/main/java/com/keyagree/service/CryptoService.java#L129-L132)
- [test-api.http:100-107](file://test-api.http#L100-L107)

### 数据模型与密钥派生流程
- 会话模型（Session）
  - 字段：sessionId、nonceA、nonceB、timestampA、timestampB、encryptionKey、macKey、iv、status、sequenceNumber、createdAt、expiresAt
  - 状态枚举：INITIATED、RESPONDED、KEY_DERIVED、CONFIRMED、ACTIVE、CLOSED
  - 敏感数据清理：提供clearSensitiveData方法
- 密钥派生（HKDFUtil）
  - 输入：salt=Hash(sessionId)，IKM=Nonce_A || Nonce_B
  - 输出：K_enc（AES-256）、K_mac（HMAC-SHA256）、K_iv（GCM IV）

```mermaid
flowchart TD
Start(["开始"]) --> Concat["拼接 IKM = Nonce_A || Nonce_B"]
Concat --> Salt["salt = Hash(SessionID)"]
Salt --> HKDF["HKDF-Extract + Expand(info)"]
HKDF --> Out1["K_enc (32字节)"]
HKDF --> Out2["K_mac (32字节)"]
HKDF --> Out3["K_iv (12字节)"]
Out1 --> End(["结束"])
Out2 --> End
Out3 --> End
```

图表来源
- [CryptoService.java:98-109](file://src/main/java/com/keyagree/service/CryptoService.java#L98-L109)
- [HKDFUtil.java:36-44](file://src/main/java/com/keyagree/util/HKDFUtil.java#L36-L44)
- [Session.java:12-55](file://src/main/java/com/keyagree/model/Session.java#L12-L55)

## 依赖分析
- 控制器依赖
  - CryptoService：随机数、签名/验签、哈希、HMAC、加解密、HKDF
  - CertificateService：证书加载、公钥提取、证书校验
  - SessionService：会话存取、状态校验、时效与序列号校验
  - CryptoConfig：配置读取（时效、Nonce长度、HKDF info）
- 外部依赖
  - Redis：会话持久化与会话ID集合（防重放）
  - BouncyCastle：密码学算法提供者

```mermaid
graph LR
IC["InitiatorController"] --> CS["CryptoService"]
IC --> CertS["CertificateService"]
IC --> SS["SessionService"]
IC --> CC["CryptoConfig"]
SS --> Redis["RedisTemplate"]
CS --> BC["BouncyCastleProvider"]
```

图表来源
- [InitiatorController.java:25-29](file://src/main/java/com/keyagree/controller/InitiatorController.java#L25-L29)
- [CryptoService.java:31-35](file://src/main/java/com/keyagree/service/CryptoService.java#L31-L35)
- [SessionService.java:18-37](file://src/main/java/com/keyagree/service/SessionService.java#L18-L37)
- [CryptoConfig.java:10-31](file://src/main/java/com/keyagree/config/CryptoConfig.java#L10-L31)

章节来源
- [application.yml:8-17](file://src/main/resources/application.yml#L8-L17)

## 性能考虑
- 密钥派生与HMAC计算为CPU密集型，建议在高并发场景下：
  - 合理设置Redis连接池参数
  - 控制会话TTL与清理策略，避免内存膨胀
  - 对外暴露的请求体字段尽量短小，减少序列化开销
- 时间戳校验与Nonce绑定可有效降低重放风险，同时避免过长的会话生命周期

## 故障排查指南
- 常见错误码与定位
  - CERTIFICATE_INVALID：证书格式或链验证失败
  - SIGNATURE_INVALID：签名验证失败，检查证书与签名算法一致性
  - NONCE_MISMATCH：Nonce不匹配，检查步骤1与步骤3的参数一致性
  - TIMESTAMP_INVALID：时间戳超时，检查客户端时钟同步
  - SESSION_NOT_FOUND/SESSION_EXPIRED/SESSION_CLOSED：会话状态异常，检查会话生命周期与状态流转
  - MAC_VERIFICATION_FAILED：确认MAC失败，检查HKDF派生与HMAC计算一致性
- 排查步骤
  - 确认证书与密钥库配置正确
  - 核对请求体字段与Base64编码
  - 检查Redis可用性与会话TTL
  - 查看日志级别与异常栈信息

章节来源
- [KeyAgreementException.java:7-21](file://src/main/java/com/keyagree/exception/KeyAgreementException.java#L7-L21)
- [SessionService.java:94-124](file://src/main/java/com/keyagree/service/SessionService.java#L94-L124)
- [CryptoService.java:114-132](file://src/main/java/com/keyagree/service/CryptoService.java#L114-L132)

## 结论
发起方API围绕四步密钥协商提供了清晰的接口边界与强一致的安全保障。通过证书与签名、Nonce绑定、时间戳校验、HKDF密钥派生与双向MAC确认，系统在易用的同时兼顾安全性与可维护性。建议在生产环境配合完善的监控与告警体系，持续优化会话生命周期与资源使用。

## 附录
- 配置要点
  - 时效窗口（t-max-seconds）、Nonce长度、会话TTL倍数、HKDF info
- 测试脚本
  - 包含完整流程的请求/响应示例，便于快速集成与回归测试

章节来源
- [application.yml:19-24](file://src/main/resources/application.yml#L19-L24)
- [test-api.http:1-138](file://test-api.http#L1-L138)