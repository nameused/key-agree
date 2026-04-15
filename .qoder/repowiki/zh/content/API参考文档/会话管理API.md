# 会话管理API

<cite>
**本文档引用的文件**
- [SessionController.java](file://src/main/java/com/keyagree/controller/SessionController.java)
- [SessionService.java](file://src/main/java/com/keyagree/service/SessionService.java)
- [Session.java](file://src/main/java/com/keyagree/model/Session.java)
- [EncryptRequest.java](file://src/main/java/com/keyagree/dto/EncryptRequest.java)
- [DecryptRequest.java](file://src/main/java/com/keyagree/dto/DecryptRequest.java)
- [EncryptResponse.java](file://src/main/java/com/keyagree/dto/EncryptResponse.java)
- [DecryptResponse.java](file://src/main/java/com/keyagree/dto/DecryptResponse.java)
- [CryptoService.java](file://src/main/java/com/keyagree/service/CryptoService.java)
- [CryptoConfig.java](file://src/main/java/com/keyagree/config/CryptoConfig.java)
- [application.yml](file://src/main/resources/application.yml)
- [KeyAgreementException.java](file://src/main/java/com/keyagree/exception/KeyAgreementException.java)
- [test-api.http](file://test-api.http)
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

## 简介

本文件为会话管理和加密通信API的详细参考文档。系统实现了基于椭圆曲线Diffie-Hellman密钥协商协议的安全通信框架，提供完整的会话生命周期管理、数据加密解密和密钥管理功能。该系统采用AES-GCM对称加密算法，结合HMAC实现数据完整性保护，并通过Redis实现会话状态持久化存储。

## 项目结构

系统采用分层架构设计，主要包含以下层次：

```mermaid
graph TB
subgraph "表现层"
SC[SessionController]
IC[InitiatorController]
RC[ResponderController]
end
subgraph "业务逻辑层"
SS[SessionService]
CS[CryptoService]
CertS[CertificateService]
end
subgraph "数据模型层"
SM[Session]
ER[EncryptRequest]
DR[DecryptRequest]
ES[EncryptResponse]
DS[DecryptResponse]
end
subgraph "基础设施"
Redis[(Redis数据库)]
BC[BouncyCastle加密库]
Config[配置文件]
end
SC --> SS
SC --> CS
SS --> Redis
CS --> BC
SC --> SM
SS --> SM
SM --> Redis
```

**图表来源**
- [SessionController.java:1-158](file://src/main/java/com/keyagree/controller/SessionController.java#L1-L158)
- [SessionService.java:1-141](file://src/main/java/com/keyagree/service/SessionService.java#L1-L141)
- [CryptoService.java:1-190](file://src/main/java/com/keyagree/service/CryptoService.java#L1-L190)

**章节来源**
- [SessionController.java:1-158](file://src/main/java/com/keyagree/controller/SessionController.java#L1-L158)
- [SessionService.java:1-141](file://src/main/java/com/keyagree/service/SessionService.java#L1-L141)
- [CryptoService.java:1-190](file://src/main/java/com/keyagree/service/CryptoService.java#L1-L190)

## 核心组件

### 会话状态管理

系统定义了完整的会话生命周期状态：

```mermaid
stateDiagram-v2
[*] --> INITIATED
INITIATED --> RESPONDED
RESPONDED --> KEY_DERIVED
KEY_DERIVED --> CONFIRMED
CONFIRMED --> ACTIVE
ACTIVE --> CLOSED
CLOSED --> [*]
note right of INITIATED : "步骤1完成<br/>生成Nonce_A和时间戳"
note right of RESPONDED : "步骤2完成<br/>接收Nonce_B和时间戳"
note right of KEY_DERIVED : "步骤3完成<br/>派生会话密钥"
note right of CONFIRMED : "步骤4完成<br/>密钥确认完成"
note right of ACTIVE : "可进行加密通信"
note right of CLOSED : "会话结束<br/>清理敏感数据"
```

**图表来源**
- [Session.java:48-55](file://src/main/java/com/keyagree/model/Session.java#L48-L55)

### 数据传输对象

系统使用DTO模式封装API请求和响应数据：

```mermaid
classDiagram
class EncryptRequest {
+String sessionId
+String plaintext
}
class DecryptRequest {
+String sessionId
+long seq
+String ciphertext
+String tag
}
class EncryptResponse {
+String sessionId
+long seq
+String ciphertext
+String tag
}
class DecryptResponse {
+String sessionId
+long seq
+String plaintext
}
EncryptRequest --> EncryptResponse : "请求-响应"
DecryptRequest --> DecryptResponse : "请求-响应"
```

**图表来源**
- [EncryptRequest.java:1-17](file://src/main/java/com/keyagree/dto/EncryptRequest.java#L1-L17)
- [DecryptRequest.java:1-24](file://src/main/java/com/keyagree/dto/DecryptRequest.java#L1-L24)
- [EncryptResponse.java:1-22](file://src/main/java/com/keyagree/dto/EncryptResponse.java#L1-L22)
- [DecryptResponse.java:1-19](file://src/main/java/com/keyagree/dto/DecryptResponse.java#L1-L19)

**章节来源**
- [Session.java:1-80](file://src/main/java/com/keyagree/model/Session.java#L1-L80)
- [EncryptRequest.java:1-17](file://src/main/java/com/keyagree/dto/EncryptRequest.java#L1-L17)
- [DecryptRequest.java:1-24](file://src/main/java/com/keyagree/dto/DecryptRequest.java#L1-L24)
- [EncryptResponse.java:1-22](file://src/main/java/com/keyagree/dto/EncryptResponse.java#L1-L22)
- [DecryptResponse.java:1-19](file://src/main/java/com/keyagree/dto/DecryptResponse.java#L1-L19)

## 架构概览

系统采用RESTful API设计，提供完整的密钥协商协议实现：

```mermaid
sequenceDiagram
participant Client as 客户端
participant SC as SessionController
participant SS as SessionService
participant CS as CryptoService
participant Redis as Redis缓存
Client->>SC : POST /api/session/encrypt
SC->>SS : validateAndGetSession(sessionId)
SS->>Redis : 查询会话状态
Redis-->>SS : 返回会话信息
SS-->>SC : 验证通过的会话
SC->>CS : decodeBase64(plaintext)
CS-->>SC : 解码后的明文
SC->>CS : encrypt(明文, 密钥, IV, AAD)
CS-->>SC : 加密结果(密文+标签)
SC->>SS : updateSession(session)
SS->>Redis : 更新会话状态
Redis-->>SS : 确认更新
SC-->>Client : EncryptResponse
Note over Client,Redis : 整个过程保持会话状态ACTIVE
```

**图表来源**
- [SessionController.java:29-86](file://src/main/java/com/keyagree/controller/SessionController.java#L29-L86)
- [SessionService.java:108-124](file://src/main/java/com/keyagree/service/SessionService.java#L108-L124)
- [CryptoService.java:137-153](file://src/main/java/com/keyagree/service/CryptoService.java#L137-L153)

## 详细组件分析

### SessionController API端点

#### 1. 数据加密端点

**端点信息**
- HTTP方法: POST
- URL模式: `/api/session/encrypt`
- 功能: 对会话中的明文数据进行加密

**请求参数**
- sessionId: 会话标识符（必填）
- plaintext: Base64编码的明文数据（必填）

**响应数据结构**
- sessionId: 会话标识符
- seq: 序列号
- ciphertext: Base64编码的密文
- tag: Base64编码的认证标签

**认证要求**: 无直接认证，但需要有效的会话状态

**加密流程**

```mermaid
flowchart TD
Start([开始加密]) --> ValidateSession["验证会话状态<br/>必须为ACTIVE"]
ValidateSession --> CheckActive{"会话活跃?"}
CheckActive --> |否| ErrorSession["抛出异常:<br/>会话未激活"]
CheckActive --> |是| IncSeq["递增序列号"]
IncSeq --> DecodePlaintext["Base64解码明文"]
DecodePlaintext --> GenIV["生成12字节随机IV"]
GenIV --> BuildAAD["构建AAD:<br/>sessionId:seq"]
BuildAAD --> EncryptData["AES-256-GCM加密"]
EncryptData --> SplitCT["分离密文和认证标签"]
SplitCT --> AttachIV["将IV附加到密文前部"]
AttachIV --> UpdateSession["更新会话状态"]
UpdateSession --> BuildResponse["构建响应对象"]
BuildResponse --> End([返回加密结果])
ErrorSession --> End
```

**图表来源**
- [SessionController.java:29-86](file://src/main/java/com/keyagree/controller/SessionController.java#L29-L86)

**章节来源**
- [SessionController.java:29-86](file://src/main/java/com/keyagree/controller/SessionController.java#L29-L86)
- [EncryptRequest.java:1-17](file://src/main/java/com/keyagree/dto/EncryptRequest.java#L1-L17)
- [EncryptResponse.java:1-22](file://src/main/java/com/keyagree/dto/EncryptResponse.java#L1-L22)

#### 2. 数据解密端点

**端点信息**
- HTTP方法: POST
- URL模式: `/api/session/decrypt`
- 功能: 对会话中的密文数据进行解密

**请求参数**
- sessionId: 会话标识符（必填）
- seq: 序列号（必填）
- ciphertext: Base64编码的密文（必填）
- tag: Base64编码的认证标签（必填）

**响应数据结构**
- sessionId: 会话标识符
- seq: 序列号
- plaintext: Base64编码的明文

**认证要求**: 无直接认证，但需要有效的会话状态和正确的序列号

**解密流程**

```mermaid
flowchart TD
Start([开始解密]) --> ValidateSession["验证会话状态<br/>必须为ACTIVE"]
ValidateSession --> CheckActive{"会话活跃?"}
CheckActive --> |否| ErrorSession["抛出异常:<br/>会话未激活"]
CheckActive --> |是| ValidateSeq["验证序列号<br/>防重放攻击"]
ValidateSeq --> CheckSeq{"序列号有效?"}
CheckSeq --> |否| ErrorSeq["抛出异常:<br/>序列号无效"]
CheckSeq --> |是| DecodeData["Base64解码密文和标签"]
DecodeData --> SplitIV["分离IV(前12字节)"]
SplitIV --> RebuildCT["重组密文+标签"]
RebuildCT --> BuildAAD["构建AAD:<br/>sessionId:seq"]
BuildAAD --> DecryptData["AES-256-GCM解密"]
DecryptData --> BuildResponse["构建响应对象"]
BuildResponse --> End([返回解密结果])
ErrorSession --> End
ErrorSeq --> End
```

**图表来源**
- [SessionController.java:91-140](file://src/main/java/com/keyagree/controller/SessionController.java#L91-L140)

**章节来源**
- [SessionController.java:91-140](file://src/main/java/com/keyagree/controller/SessionController.java#L91-L140)
- [DecryptRequest.java:1-24](file://src/main/java/com/keyagree/dto/DecryptRequest.java#L1-L24)
- [DecryptResponse.java:1-19](file://src/main/java/com/keyagree/dto/DecryptResponse.java#L1-L19)

#### 3. 会话状态查询端点

**端点信息**
- HTTP方法: GET
- URL模式: `/api/session/status/{sessionId}`
- 功能: 查询指定会话的状态信息

**请求参数**
- sessionId: 会话标识符（路径参数）

**响应数据结构**
- sessionId: 会话标识符
- status: 会话状态
- createdAt: 创建时间
- expiresAt: 过期时间
- sequenceNumber: 当前序列号

**认证要求**: 无直接认证

**章节来源**
- [SessionController.java:142-156](file://src/main/java/com/keyagree/controller/SessionController.java#L142-L156)

#### 4. 会话关闭端点

**端点信息**
- HTTP方法: POST
- URL模式: `/api/session/close/{sessionId}`
- 功能: 关闭指定会话并清理资源

**请求参数**
- sessionId: 会话标识符（路径参数）

**响应数据结构**
- 成功消息: "会话已关闭"

**认证要求**: 无直接认证

**关闭流程**

```mermaid
flowchart TD
Start([开始关闭会话]) --> GetSession["获取会话信息"]
GetSession --> ClearSensitive["清理敏感数据<br/>清零密钥数组"]
ClearSensitive --> SetClosed["设置会话状态为CLOSED"]
SetClosed --> ShortRetain["短暂保留(60秒)<br/>处理延迟包"]
ShortRetain --> LogClose["记录关闭日志"]
LogClose --> End([返回成功消息])
```

**图表来源**
- [SessionController.java:145-156](file://src/main/java/com/keyagree/controller/SessionController.java#L145-L156)
- [SessionService.java:76-89](file://src/main/java/com/keyagree/service/SessionService.java#L76-L89)
- [Session.java:61-78](file://src/main/java/com/keyagree/model/Session.java#L61-L78)

**章节来源**
- [SessionController.java:145-156](file://src/main/java/com/keyagree/controller/SessionController.java#L145-L156)
- [SessionService.java:76-89](file://src/main/java/com/keyagree/service/SessionService.java#L76-L89)

### SessionService 会话管理

SessionService负责会话的完整生命周期管理：

```mermaid
classDiagram
class SessionService {
-RedisTemplate~String,Object~ redisTemplate
-CryptoConfig cryptoConfig
-String SESSION_KEY_PREFIX
-String SESSION_ID_SET_KEY
+saveSession(Session)
+getSession(String)
+sessionExists(String)
+isSessionIdUsed(String)
+updateSession(Session)
+deleteSession(String)
+validateTimestamp(long)
+validateAndGetSession(String)
+validateSequenceNumber(Session,long)
}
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
+incrementSequenceNumber()
+clearSensitiveData()
}
SessionService --> Session : "管理"
```

**图表来源**
- [SessionService.java:1-141](file://src/main/java/com/keyagree/service/SessionService.java#L1-L141)
- [Session.java:1-80](file://src/main/java/com/keyagree/model/Session.java#L1-L80)

**章节来源**
- [SessionService.java:1-141](file://src/main/java/com/keyagree/service/SessionService.java#L1-L141)
- [Session.java:1-80](file://src/main/java/com/keyagree/model/Session.java#L1-L80)

### CryptoService 加密服务

CryptoService提供完整的加密功能：

**加密算法配置**
- 对称加密: AES-256-GCM
- 哈希算法: SHA-256
- MAC算法: HMAC-SHA-256
- 签名算法: RSA-SHA256
- 随机数: SecureRandom

**密钥派生**
使用HKDF算法从协商的Nonce派生会话密钥：
- IKM = Nonce_A || Nonce_B
- Salt = Hash(SessionID)
- 输出密钥集包括: 加密密钥、MAC密钥、IV

**章节来源**
- [CryptoService.java:1-190](file://src/main/java/com/keyagree/service/CryptoService.java#L1-L190)
- [CryptoConfig.java:1-32](file://src/main/java/com/keyagree/config/CryptoConfig.java#L1-L32)

## 依赖关系分析

系统各组件之间的依赖关系如下：

```mermaid
graph TB
subgraph "控制器层"
SC[SessionController]
IC[InitiatorController]
RC[ResponderController]
end
subgraph "服务层"
SS[SessionService]
CS[CryptoService]
CertS[CertificateService]
end
subgraph "配置层"
CC[CryptoConfig]
AC[application.yml]
end
subgraph "数据访问层"
RT[RedisTemplate]
Redis[(Redis服务器)]
end
subgraph "工具层"
HKDF[HKDFUtil]
BC[BouncyCastleProvider]
end
SC --> SS
SC --> CS
SS --> RT
CS --> CC
CC --> AC
SS --> Redis
CS --> BC
SS --> HKDF
```

**图表来源**
- [SessionController.java:23-24](file://src/main/java/com/keyagree/controller/SessionController.java#L23-L24)
- [SessionService.java:18-19](file://src/main/java/com/keyagree/service/SessionService.java#L18-L19)
- [CryptoService.java:23-24](file://src/main/java/com/keyagree/service/CryptoService.java#L23-L24)
- [CryptoConfig.java:10-31](file://src/main/java/com/keyagree/config/CryptoConfig.java#L10-L31)

**章节来源**
- [SessionController.java:1-158](file://src/main/java/com/keyagree/controller/SessionController.java#L1-L158)
- [SessionService.java:1-141](file://src/main/java/com/keyagree/service/SessionService.java#L1-L141)
- [CryptoService.java:1-190](file://src/main/java/com/keyagree/service/CryptoService.java#L1-L190)

## 性能考虑

### 1. 缓存策略
- 使用Redis作为会话存储，支持高并发访问
- 会话TTL设置为时间戳有效期的2倍，确保会话持续可用
- 会话ID集合使用Redis Set，支持快速去重检查

### 2. 加密性能优化
- AES-GCM算法在硬件支持下性能优异
- 使用12字节IV长度，在安全性与性能间取得平衡
- Base64编码仅在传输时使用，本地处理使用原始字节数组

### 3. 内存管理
- 敏感数据使用Arrays.fill()清零，防止内存泄漏
- 会话关闭后短暂保留60秒，避免网络延迟导致的数据丢失

### 4. 并发控制
- Redis操作保证原子性
- 序列号验证防止重放攻击的同时保证线程安全

## 故障排除指南

### 常见错误类型

| 错误代码 | 错误描述 | 可能原因 | 解决方案 |
|---------|---------|---------|---------|
| SESSION_001 | 会话不存在 | 会话ID错误或已过期 | 检查会话ID有效性，重新发起密钥协商 |
| SESSION_002 | 会话已过期 | 超过TTL时间限制 | 在会话有效期内使用，或重新建立会话 |
| SESSION_003 | 会话已关闭 | 会话已被主动关闭 | 重新发起密钥协商建立新会话 |
| SEQ_001 | 序列号无效 | 重放攻击或重复使用 | 检查序列号递增，避免重复使用相同序列号 |
| CRYPTO_001 | 加密失败 | 密钥或参数错误 | 验证密钥有效性，检查加密参数 |

### 调试建议

1. **启用详细日志**
   ```yaml
   logging:
     level:
       com.keyagree: DEBUG
   ```

2. **检查Redis连接**
   - 确认Redis服务器正常运行
   - 验证连接参数配置正确
   - 检查Redis内存使用情况

3. **验证证书配置**
   - 确认证书文件存在且可读
   - 验证证书链完整性
   - 检查证书有效期

**章节来源**
- [KeyAgreementException.java:7-37](file://src/main/java/com/keyagree/exception/KeyAgreementException.java#L7-L37)
- [application.yml:39-42](file://src/main/resources/application.yml#L39-L42)

## 结论

本会话管理API提供了完整的安全通信解决方案，具有以下特点：

1. **安全性**: 采用标准的椭圆曲线Diffie-Hellman密钥协商协议，结合AES-GCM加密和HMAC完整性保护
2. **可靠性**: 通过序列号机制防止重放攻击，会话状态管理确保通信的有序性
3. **可扩展性**: 基于Spring Boot框架，易于集成和扩展
4. **易用性**: 清晰的API设计和完整的错误处理机制

系统适用于需要安全通信的场景，如金融交易、身份认证、数据传输等应用。通过合理的配置和使用，可以为企业提供可靠的加密通信基础能力。