# API参考文档

<cite>
**本文档引用的文件**
- [InitiatorController.java](file://src/main/java/com/keyagree/controller/InitiatorController.java)
- [ResponderController.java](file://src/main/java/com/keyagree/controller/ResponderController.java)
- [SessionController.java](file://src/main/java/com/keyagree/controller/SessionController.java)
- [Step1Request.java](file://src/main/java/com/keyagree/dto/Step1Request.java)
- [Step1Response.java](file://src/main/java/com/keyagree/dto/Step1Response.java)
- [Step2Request.java](file://src/main/java/com/keyagree/dto/Step2Request.java)
- [Step2Response.java](file://src/main/java/com/keyagree/dto/Step2Response.java)
- [Step3Request.java](file://src/main/java/com/keyagree/dto/Step3Request.java)
- [Step3Response.java](file://src/main/java/com/keyagree/dto/Step3Response.java)
- [Step4Request.java](file://src/main/java/com/keyagree/dto/Step4Request.java)
- [Step4Response.java](file://src/main/java/com/keyagree/dto/Step4Response.java)
- [EncryptRequest.java](file://src/main/java/com/keyagree/dto/EncryptRequest.java)
- [EncryptResponse.java](file://src/main/java/com/keyagree/dto/EncryptResponse.java)
- [DecryptRequest.java](file://src/main/java/com/keyagree/dto/DecryptRequest.java)
- [DecryptResponse.java](file://src/main/java/com/keyagree/dto/DecryptResponse.java)
- [Session.java](file://src/main/java/com/keyagree/model/Session.java)
- [CryptoService.java](file://src/main/java/com/keyagree/service/CryptoService.java)
- [SessionService.java](file://src/main/java/com/keyagree/service/SessionService.java)
- [application.yml](file://src/main/resources/application.yml)
</cite>

## 目录
1. [简介](#简介)
2. [项目结构](#项目结构)
3. [核心组件](#核心组件)
4. [架构概览](#架构概览)
5. [详细组件分析](#详细组件分析)
6. [依赖关系分析](#依赖关系分析)
7. [性能考虑](#性能考虑)
8. [故障排除指南](#故障排除指南)
9. [结论](#结论)
10. [附录](#附录)

## 简介

密钥协商系统是一个基于TLS 1.3风格的双阶段密钥交换协议实现，支持安全的端到端加密通信。该系统采用椭圆曲线Diffie-Hellman密钥交换结合数字签名验证，确保密钥协商过程的机密性和完整性。

系统包含三个主要控制器：
- **InitiatorController（发起方控制器）**：负责启动密钥协商流程
- **ResponderController（响应方控制器）**：负责响应密钥协商请求
- **SessionController（会话控制器）**：负责加密通信和会话管理

## 项目结构

```mermaid
graph TB
subgraph "控制器层"
IC[InitiatorController<br/>发起方密钥协商]
RC[ResponderController<br/>响应方密钥协商]
SC[SessionController<br/>会话管理和加密通信]
end
subgraph "服务层"
CS[CryptoService<br/>加密服务]
SS[SessionService<br/>会话服务]
CertS[CertificateService<br/>证书服务]
end
subgraph "数据传输对象"
DTO1[Step1Request/Response<br/>协商步骤1]
DTO2[Step2Request/Response<br/>协商步骤2]
DTO3[Step3Request/Response<br/>协商步骤3]
DTO4[Step4Request/Response<br/>协商步骤4]
DTO5[Encrypt/Decrypt<br/>加密通信]
end
subgraph "模型层"
S[Session<br/>会话状态管理]
end
IC --> CS
IC --> SS
IC --> CertS
RC --> CS
RC --> SS
RC --> CertS
SC --> CS
SC --> SS
IC --> DTO1
IC --> DTO3
IC --> DTO4
RC --> DTO2
RC --> DTO4
SC --> DTO5
SS --> S
```

**图表来源**
- [InitiatorController.java:19-242](file://src/main/java/com/keyagree/controller/InitiatorController.java#L19-L242)
- [ResponderController.java:18-178](file://src/main/java/com/keyagree/controller/ResponderController.java#L18-L178)
- [SessionController.java:17-158](file://src/main/java/com/keyagree/controller/SessionController.java#L17-L158)

**章节来源**
- [application.yml:1-42](file://src/main/resources/application.yml#L1-L42)

## 核心组件

### 发起方控制器（InitiatorController）

发起方控制器负责启动整个密钥协商流程，包括生成初始参数、发送协商请求和完成密钥确认。

### 响应方控制器（ResponderController）

响应方控制器负责处理发起方的协商请求，生成响应参数并完成密钥确认流程。

### 会话控制器（SessionController）

会话控制器负责管理加密通信会话，提供数据加密、解密和会话生命周期管理功能。

**章节来源**
- [InitiatorController.java:23-242](file://src/main/java/com/keyagree/controller/InitiatorController.java#L23-L242)
- [ResponderController.java:22-178](file://src/main/java/com/keyagree/controller/ResponderController.java#L22-L178)
- [SessionController.java:21-158](file://src/main/java/com/keyagree/controller/SessionController.java#L21-L158)

## 架构概览

```mermaid
sequenceDiagram
participant Client as 发起方客户端
participant Initiator as 发起方控制器
participant Responder as 响应方控制器
participant SessionMgr as 会话管理器
participant Crypto as 加密服务
participant Cert as 证书服务
Client->>Initiator : 步骤1 : 发起密钥协商
Initiator->>Crypto : 生成Nonce和SessionID
Initiator->>Cert : 获取发起方证书
Initiator->>Crypto : 计算负载哈希
Initiator->>Cert : 使用私钥签名
Initiator->>SessionMgr : 保存会话状态
Initiator-->>Client : 返回步骤1响应
Client->>Responder : 步骤2 : 响应密钥协商
Responder->>Cert : 验证发起方证书
Responder->>Crypto : 验证签名
Responder->>SessionMgr : 检查会话ID重复
Responder->>Crypto : 生成响应Nonce
Responder->>Crypto : 计算响应负载哈希
Responder->>Cert : 使用私钥签名
Responder->>Crypto : 派生会话密钥
Responder->>SessionMgr : 更新会话状态
Responder-->>Client : 返回步骤2响应
Client->>Initiator : 步骤3 : 验证响应并派生密钥
Initiator->>Cert : 验证响应方证书
Initiator->>Crypto : 验证响应方签名
Initiator->>Crypto : 派生最终会话密钥
Initiator->>SessionMgr : 更新密钥材料
Initiator-->>Client : 返回步骤3响应
Client->>Initiator : 步骤4 : 发送密钥确认
Initiator->>Crypto : 计算MAC_A
Initiator->>SessionMgr : 更新会话状态
Initiator-->>Client : 返回确认消息
Client->>Responder : 步骤4 : 验证确认并响应
Responder->>Crypto : 验证MAC_A
Responder->>Crypto : 计算MAC_B
Responder->>SessionMgr : 设置会话为已确认
Responder-->>Client : 返回确认响应
Client->>SessionMgr : 开始加密通信
SessionMgr-->>Client : 会话已激活
```

**图表来源**
- [InitiatorController.java:35-242](file://src/main/java/com/keyagree/controller/InitiatorController.java#L35-L242)
- [ResponderController.java:33-178](file://src/main/java/com/keyagree/controller/ResponderController.java#L33-L178)
- [SessionController.java:29-158](file://src/main/java/com/keyagree/controller/SessionController.java#L29-L158)

## 详细组件分析

### 发起方控制器API规范

#### 步骤1：发起密钥协商
- **HTTP方法**: POST
- **URL模式**: `/api/initiator/step1`
- **功能**: 生成新鲜参数，构造明文，计算签名，发送报文

**请求示例**:
```json
{
  "cert": "MIIF...",
  "payload": {
    "nonce": "base64_nonce",
    "timestamp": 1640995200000,
    "sessionId": "uuid-session-id"
  },
  "signature": "base64_signature"
}
```

**响应示例**:
```json
{
  "cert": "MIIF...",
  "payload": {
    "nonce": "base64_nonce",
    "timestamp": 1640995200000,
    "sessionId": "uuid-session-id"
  },
  "signature": "base64_signature"
}
```

**请求参数说明**:
- `cert`: 发起方证书（Base64编码）
- `payload.nonce`: Nonce_A（Base64编码）
- `payload.timestamp`: 时间戳A
- `payload.sessionId`: 会话ID_A
- `signature`: 数字签名（Base64编码）

**响应数据结构**:
- `cert`: 发起方证书（Base64编码）
- `payload.nonce`: Nonce_A（Base64编码）
- `payload.timestamp`: 时间戳A
- `payload.sessionId`: 会话ID_A
- `signature`: 数字签名（Base64编码）

**章节来源**
- [InitiatorController.java:35-87](file://src/main/java/com/keyagree/controller/InitiatorController.java#L35-L87)
- [Step1Request.java:1-34](file://src/main/java/com/keyagree/dto/Step1Request.java#L1-L34)
- [Step1Response.java:1-32](file://src/main/java/com/keyagree/dto/Step1Response.java#L1-L32)

#### 步骤3：验证响应并派生密钥
- **HTTP方法**: POST
- **URL模式**: `/api/initiator/step3`
- **功能**: 验证响应方身份，确认参数完整性，计算会话密钥

**请求示例**:
```json
{
  "cert": "MIIF...",
  "payload": {
    "nonceA": "base64_nonce_a",
    "nonceB": "base64_nonce_b",
    "timestamp": 1640995200000,
    "sessionId": "uuid-session-id"
  },
  "signature": "base64_signature"
}
```

**响应示例**:
```json
{
  "sessionId": "uuid-session-id",
  "status": "KEY_DERIVED",
  "message": "密钥派生成功"
}
```

**请求参数说明**:
- `cert`: 响应方证书（Base64编码）
- `payload.nonceA`: Nonce_A（Base64编码）
- `payload.nonceB`: Nonce_B（Base64编码）
- `payload.timestamp`: 时间戳B
- `payload.sessionId`: 会话ID_A
- `signature`: 数字签名（Base64编码）

**响应数据结构**:
- `sessionId`: 会话ID
- `status`: "KEY_DERIVED"
- `message`: "密钥派生成功"

**章节来源**
- [InitiatorController.java:93-165](file://src/main/java/com/keyagree/controller/InitiatorController.java#L93-L165)
- [Step3Request.java:1-38](file://src/main/java/com/keyagree/dto/Step3Request.java#L1-L38)
- [Step3Response.java:1-19](file://src/main/java/com/keyagree/dto/Step3Response.java#L1-L19)

#### 步骤4：发送密钥确认
- **HTTP方法**: POST
- **URL模式**: `/api/initiator/step4/confirm`
- **功能**: 计算并发送密钥确认MAC

**请求示例**:
```json
{
  "sessionId": "uuid-session-id",
  "mac": "base64_mac",
  "confirmId": "confirm_A"
}
```

**响应示例**:
```json
{
  "sessionId": "uuid-session-id",
  "mac": "base64_mac",
  "confirmId": "confirm_A",
  "status": "CONFIRM_SENT",
  "message": "密钥确认已发送"
}
```

**请求参数说明**:
- `sessionId`: 会话ID
- `mac`: MAC值（Base64编码）
- `confirmId`: "confirm_A"

**响应数据结构**:
- `sessionId`: 会话ID
- `mac`: MAC值（Base64编码）
- `confirmId`: "confirm_A"
- `status`: "CONFIRM_SENT"
- `message`: "密钥确认已发送"

**章节来源**
- [InitiatorController.java:170-202](file://src/main/java/com/keyagree/controller/InitiatorController.java#L170-L202)
- [Step4Request.java:1-20](file://src/main/java/com/keyagree/dto/Step4Request.java#L1-L20)
- [Step4Response.java:1-25](file://src/main/java/com/keyagree/dto/Step4Response.java#L1-L25)

#### 步骤4：验证响应方的MAC确认
- **HTTP方法**: POST
- **URL模式**: `/api/initiator/step4/verify`
- **功能**: 验证响应方的MAC确认并激活会话

**请求示例**:
```json
{
  "sessionId": "uuid-session-id",
  "mac": "base64_mac",
  "confirmId": "confirm_B"
}
```

**响应示例**:
```json
{
  "sessionId": "uuid-session-id",
  "status": "ACTIVE",
  "message": "密钥协商完成，会话已激活"
}
```

**请求参数说明**:
- `sessionId`: 会话ID
- `mac`: MAC值（Base64编码）
- `confirmId`: "confirm_B"

**响应数据结构**:
- `sessionId`: 会话ID
- `status`: "ACTIVE"
- `message`: "密钥协商完成，会话已激活"

**章节来源**
- [InitiatorController.java:207-240](file://src/main/java/com/keyagree/controller/InitiatorController.java#L207-L240)

### 响应方控制器API规范

#### 步骤2：响应密钥协商
- **HTTP方法**: POST
- **URL模式**: `/api/responder/step2`
- **功能**: 验证发起方身份，生成响应参数

**请求示例**:
```json
{
  "cert": "MIIF...",
  "payload": {
    "nonce": "base64_nonce",
    "timestamp": 1640995200000,
    "sessionId": "uuid-session-id"
  },
  "signature": "base64_signature"
}
```

**响应示例**:
```json
{
  "cert": "MIIF...",
  "payload": {
    "nonceA": "base64_nonce_a",
    "nonceB": "base64_nonce_b",
    "timestamp": 1640995200000,
    "sessionId": "uuid-session-id"
  },
  "signature": "base64_signature"
}
```

**请求参数说明**:
- `cert`: 发起方证书（Base64编码）
- `payload.nonce`: Nonce_A（Base64编码）
- `payload.timestamp`: 时间戳A
- `payload.sessionId`: 会话ID_A
- `signature`: 数字签名（Base64编码）

**响应数据结构**:
- `cert`: 响应方证书（Base64编码）
- `payload.nonceA`: Nonce_A（Base64编码）
- `payload.nonceB`: Nonce_B（Base64编码）
- `payload.timestamp`: 时间戳B
- `payload.sessionId`: 会话ID_A
- `signature`: 数字签名（Base64编码）

**章节来源**
- [ResponderController.java:33-133](file://src/main/java/com/keyagree/controller/ResponderController.java#L33-L133)
- [Step2Request.java:1-38](file://src/main/java/com/keyagree/dto/Step2Request.java#L1-L38)
- [Step2Response.java:1-35](file://src/main/java/com/keyagree/dto/Step2Response.java#L1-L35)

#### 步骤4：验证发起方的MAC确认并响应
- **HTTP方法**: POST
- **URL模式**: `/api/responder/step4/verify`
- **功能**: 验证发起方的MAC确认并生成自己的确认

**请求示例**:
```json
{
  "sessionId": "uuid-session-id",
  "mac": "base64_mac",
  "confirmId": "confirm_A"
}
```

**响应示例**:
```json
{
  "sessionId": "uuid-session-id",
  "mac": "base64_mac",
  "confirmId": "confirm_B",
  "status": "CONFIRMED",
  "message": "密钥确认成功"
}
```

**请求参数说明**:
- `sessionId`: 会话ID
- `mac`: MAC值（Base64编码）
- `confirmId`: "confirm_A"

**响应数据结构**:
- `sessionId`: 会话ID
- `mac`: MAC值（Base64编码）
- `confirmId`: "confirm_B"
- `status`: "CONFIRMED"
- `message`: "密钥确认成功"

**章节来源**
- [ResponderController.java:138-176](file://src/main/java/com/keyagree/controller/ResponderController.java#L138-L176)

### 会话控制器API规范

#### 步骤5：加密数据
- **HTTP方法**: POST
- **URL模式**: `/api/session/encrypt`
- **功能**: 对明文数据进行加密，生成密文和认证标签

**请求示例**:
```json
{
  "sessionId": "uuid-session-id",
  "plaintext": "base64_plaintext"
}
```

**响应示例**:
```json
{
  "sessionId": "uuid-session-id",
  "seq": 1,
  "ciphertext": "base64_ciphertext",
  "tag": "base64_tag"
}
```

**请求参数说明**:
- `sessionId`: 会话ID
- `plaintext`: 明文数据（Base64编码）

**响应数据结构**:
- `sessionId`: 会话ID
- `seq`: 序列号
- `ciphertext`: 密文（Base64编码）
- `tag`: 认证标签（Base64编码）

**章节来源**
- [SessionController.java:29-86](file://src/main/java/com/keyagree/controller/SessionController.java#L29-L86)
- [EncryptRequest.java:1-17](file://src/main/java/com/keyagree/dto/EncryptRequest.java#L1-L17)
- [EncryptResponse.java:1-22](file://src/main/java/com/keyagree/dto/EncryptResponse.java#L1-L22)

#### 步骤5：解密数据
- **HTTP方法**: POST
- **URL模式**: `/api/session/decrypt`
- **功能**: 验证序列号并解密数据

**请求示例**:
```json
{
  "sessionId": "uuid-session-id",
  "seq": 1,
  "ciphertext": "base64_ciphertext",
  "tag": "base64_tag"
}
```

**响应示例**:
```json
{
  "sessionId": "uuid-session-id",
  "seq": 1,
  "plaintext": "base64_plaintext"
}
```

**请求参数说明**:
- `sessionId`: 会话ID
- `seq`: 序列号
- `ciphertext`: 密文（Base64编码）
- `tag`: 认证标签（Base64编码）

**响应数据结构**:
- `sessionId`: 会话ID
- `seq`: 序列号
- `plaintext`: 明文（Base64编码）

**章节来源**
- [SessionController.java:91-140](file://src/main/java/com/keyagree/controller/SessionController.java#L91-L140)
- [DecryptRequest.java:1-24](file://src/main/java/com/keyagree/dto/DecryptRequest.java#L1-L24)
- [DecryptResponse.java:1-19](file://src/main/java/com/keyagree/dto/DecryptResponse.java#L1-L19)

#### 步骤6：结束会话
- **HTTP方法**: POST
- **URL模式**: `/api/session/close/{sessionId}`
- **功能**: 关闭并清理会话资源

**路径参数**:
- `sessionId`: 会话ID

**响应示例**:
```json
"会话已关闭"
```

**章节来源**
- [SessionController.java:145-156](file://src/main/java/com/keyagree/controller/SessionController.java#L145-L156)

### 数据模型

```mermaid
classDiagram
class Session {
+String sessionId
+byte[] nonceA
+byte[] nonceB
+long timestampA
+long timestampB
+byte[] encryptionKey
+byte[] macKey
+byte[] iv
+SessionStatus status
+long sequenceNumber
+long createdAt
+long expiresAt
+incrementSequenceNumber() void
+clearSensitiveData() void
}
class SessionStatus {
<<enumeration>>
INITIATED
RESPONDED
KEY_DERIVED
CONFIRMED
ACTIVE
CLOSED
}
Session --> SessionStatus : uses
```

**图表来源**
- [Session.java:8-80](file://src/main/java/com/keyagree/model/Session.java#L8-L80)

## 依赖关系分析

```mermaid
graph TB
subgraph "外部依赖"
BC[BouncyCastle Provider]
Redis[Redis数据库]
JKS[Java Keystore]
end
subgraph "内部组件"
IC[InitiatorController]
RC[ResponderController]
SC[SessionController]
CS[CryptoService]
SS[SessionService]
CertS[CertificateService]
end
IC --> CS
IC --> SS
IC --> CertS
RC --> CS
RC --> SS
RC --> CertS
SC --> CS
SC --> SS
CS --> BC
SS --> Redis
CertS --> JKS
subgraph "配置依赖"
Config[application.yml]
end
Config --> CS
Config --> SS
```

**图表来源**
- [CryptoService.java:31-35](file://src/main/java/com/keyagree/service/CryptoService.java#L31-L35)
- [SessionService.java:18-19](file://src/main/java/com/keyagree/service/SessionService.java#L18-L19)
- [application.yml:8-37](file://src/main/resources/application.yml#L8-L37)

**章节来源**
- [CryptoService.java:1-190](file://src/main/java/com/keyagree/service/CryptoService.java#L1-L190)
- [SessionService.java:1-141](file://src/main/java/com/keyagree/service/SessionService.java#L1-L141)

## 性能考虑

### 加密性能优化
- **硬件加速**: 利用BouncyCastle Provider提供的硬件加速功能
- **内存管理**: 实现敏感数据的安全擦除机制
- **连接池**: Redis连接池配置优化

### 缓存策略
- **会话缓存**: 使用Redis存储会话状态，支持分布式部署
- **证书缓存**: 证书验证结果缓存减少重复验证开销
- **密钥缓存**: 派生的会话密钥在内存中缓存

### 并发处理
- **线程安全**: 所有加密操作都是线程安全的
- **原子操作**: 会话状态更新使用原子操作保证一致性

## 故障排除指南

### 常见错误码

| 错误码 | 描述 | 可能原因 | 解决方案 |
|--------|------|----------|----------|
| CERTIFICATE_INVALID | 证书无效 | 证书格式错误或签名验证失败 | 检查证书链完整性，验证证书有效期 |
| SIGNATURE_INVALID | 签名无效 | 数字签名验证失败 | 确保使用正确的私钥进行签名，检查负载完整性 |
| NONCE_MISMATCH | Nonce不匹配 | 会话参数不一致 | 检查会话ID和Nonce的对应关系 |
| REPLAY_ATTACK | 重放攻击 | 会话ID重复使用 | 实施会话ID去重检查机制 |
| TIMESTAMP_INVALID | 时间戳无效 | 请求超时或系统时间不同步 | 校准系统时间，调整t-max配置 |
| KEY_DERIVATION_FAILED | 密钥派生失败 | HKDF算法执行错误 | 检查输入参数和随机数生成器 |
| MAC_VERIFICATION_FAILED | MAC验证失败 | 会话密钥不匹配或篡改检测 | 验证会话状态，重新协商密钥 |
| ENCRYPTION_FAILED | 加密失败 | AES-GCM加密异常 | 检查密钥长度和IV生成 |
| DECRYPTION_FAILED | 解密失败 | 密文损坏或密钥错误 | 验证密文格式和会话状态 |

### 调试建议

1. **日志分析**: 启用DEBUG级别日志查看详细的加密过程
2. **证书验证**: 使用openssl工具验证证书链
3. **网络抓包**: 使用Wireshark分析TLS握手过程
4. **性能监控**: 监控Redis连接池使用情况

**章节来源**
- [SessionService.java:94-138](file://src/main/java/com/keyagree/service/SessionService.java#L94-L138)

## 结论

本密钥协商系统提供了完整的端到端加密通信解决方案，具有以下特点：

1. **安全性**: 采用标准的TLS 1.3风格密钥交换协议，确保机密性和完整性
2. **可扩展性**: 基于Spring Boot框架，支持微服务架构部署
3. **可靠性**: 实现了完整的错误处理和恢复机制
4. **易用性**: 提供清晰的API接口和详细的文档

系统适用于需要高安全性的应用场景，如金融交易、医疗数据传输等敏感信息保护需求。

## 附录

### 配置参数说明

| 参数名称 | 默认值 | 描述 |
|----------|--------|------|
| t-max-seconds | 300 | 时效检查最大时间差（秒） |
| nonce-length | 32 | Nonce长度（字节） |
| session-ttl-multiplier | 2 | 会话TTL倍数 |
| hkdf-info | "KeyAgreement-RS-SIG v1" | HKDF协议标识 |

### 加密算法配置

- **签名算法**: SHA256withRSA
- **HMAC算法**: HmacSHA256
- **对称加密**: AES/GCM/NoPadding
- **随机数生成**: SecureRandom

**章节来源**
- [application.yml:19-24](file://src/main/resources/application.yml#L19-L24)
- [CryptoService.java:25-29](file://src/main/java/com/keyagree/service/CryptoService.java#L25-L29)