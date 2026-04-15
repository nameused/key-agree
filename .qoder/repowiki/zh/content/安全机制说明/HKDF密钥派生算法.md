# HKDF密钥派生算法

<cite>
**本文档引用的文件**
- [HKDFUtil.java](file://src/main/java/com/keyagree/util/HKDFUtil.java)
- [CryptoService.java](file://src/main/java/com/keyagree/service/CryptoService.java)
- [CryptoConfig.java](file://src/main/java/com/keyagree/config/CryptoConfig.java)
- [application.yml](file://src/main/resources/application.yml)
- [InitiatorController.java](file://src/main/java/com/keyagree/controller/InitiatorController.java)
- [ResponderController.java](file://src/main/java/com/keyagree/controller/ResponderController.java)
- [Session.java](file://src/main/java/com/keyagree/model/Session.java)
- [Step1Response.java](file://src/main/java/com/keyagree/dto/Step1Response.java)
- [Step2Response.java](file://src/main/java/com/keyagree/dto/Step2Response.java)
- [Step3Request.java](file://src/main/java/com/keyagree/dto/Step3Request.java)
- [Step4Request.java](file://src/main/java/com/keyagree/dto/Step4Request.java)
</cite>

## 目录
1. [简介](#简介)
2. [项目结构](#项目结构)
3. [核心组件](#核心组件)
4. [架构概览](#架构概览)
5. [详细组件分析](#详细组件分析)
6. [HKDF算法实现详解](#hkdf算法实现详解)
7. [密钥派生安全性分析](#密钥派生安全性分析)
8. [配置参数说明](#配置参数说明)
9. [实际使用示例](#实际使用示例)
10. [故障排除指南](#故障排除指南)
11. [结论](#结论)

## 简介

本项目实现了基于HKDF（HMAC-based Key Derivation Function）的密钥派生算法，用于密钥协商系统中从随机数材料派生会话密钥。该系统采用RSA数字签名进行身份认证，通过四步密钥协商流程确保通信双方能够安全地建立加密会话。

HKDF算法的核心优势在于其能够将不完美或弱随机性的输入密钥材料（IKM）转换为高质量、均匀分布的密钥材料，同时通过盐值（salt）和上下文信息（info）增强密钥的唯一性和安全性。

## 项目结构

该项目采用Spring Boot框架构建，遵循分层架构设计：

```mermaid
graph TB
subgraph "表现层"
IC[InitiatorController<br/>发起方控制器]
RC[ResponderController<br/>响应方控制器]
end
subgraph "业务逻辑层"
CS[CryptoService<br/>加密服务]
SS[SessionService<br/>会话服务]
CSer[CertificateService<br/>证书服务]
end
subgraph "工具层"
HKDF[HKDFUtil<br/>HKDF工具类]
CC[CryptoConfig<br/>加密配置]
end
subgraph "模型层"
SM[Session<br/>会话模型]
end
IC --> CS
RC --> CS
CS --> HKDF
CS --> CC
IC --> SS
RC --> SS
IC --> CSer
RC --> CSer
SS --> SM
```

**图表来源**
- [InitiatorController.java:1-242](file://src/main/java/com/keyagree/controller/InitiatorController.java#L1-L242)
- [ResponderController.java:1-178](file://src/main/java/com/keyagree/controller/ResponderController.java#L1-L178)
- [CryptoService.java:1-190](file://src/main/java/com/keyagree/service/CryptoService.java#L1-L190)
- [HKDFUtil.java:1-71](file://src/main/java/com/keyagree/util/HKDFUtil.java#L1-L71)

**章节来源**
- [application.yml:1-42](file://src/main/resources/application.yml#L1-L42)
- [CryptoConfig.java:1-32](file://src/main/java/com/keyagree/config/CryptoConfig.java#L1-L32)

## 核心组件

### HKDF工具类
HKDFUtil类提供了完整的HKDF算法实现，包括单密钥派生和多密钥集派生功能。

### 加密服务
CryptoService负责密钥协商的完整流程，包括随机数生成、密钥派生、加密解密等操作。

### 控制器层
InitiatorController和ResponderController分别处理发起方和响应方的密钥协商流程。

### 会话管理
Session类管理会话状态、密钥材料和会话元数据。

**章节来源**
- [HKDFUtil.java:7-71](file://src/main/java/com/keyagree/util/HKDFUtil.java#L7-L71)
- [CryptoService.java:21-190](file://src/main/java/com/keyagree/service/CryptoService.java#L21-L190)
- [Session.java:8-80](file://src/main/java/com/keyagree/model/Session.java#L8-L80)

## 架构概览

密钥协商系统采用四步握手协议，确保双方能够安全地建立加密会话：

```mermaid
sequenceDiagram
participant Initiator as 发起方
participant Responder as 响应方
participant Crypto as 加密服务
participant HKDF as HKDF工具
participant Session as 会话存储
Initiator->>Crypto : 生成Nonce_A和SessionID
Initiator->>Crypto : 计算签名
Initiator->>Session : 保存会话状态
Initiator->>Responder : 发送步骤1请求
Responder->>Crypto : 验证证书和签名
Responder->>Crypto : 生成Nonce_B
Responder->>Crypto : 计算响应签名
Responder->>Session : 保存Nonce_B和密钥
Responder->>Initiator : 发送步骤2响应
Initiator->>Crypto : 验证响应并派生密钥
Initiator->>Session : 保存派生的密钥
Initiator->>Crypto : 计算MAC_A
Initiator->>Responder : 发送步骤3确认
Responder->>Crypto : 验证MAC_A并计算MAC_B
Responder->>Session : 更新会话状态
Responder->>Initiator : 发送步骤4确认
Initiator->>Crypto : 验证MAC_B
Initiator->>Session : 激活会话
```

**图表来源**
- [InitiatorController.java:35-87](file://src/main/java/com/keyagree/controller/InitiatorController.java#L35-L87)
- [ResponderController.java:33-133](file://src/main/java/com/keyagree/controller/ResponderController.java#L33-L133)
- [CryptoService.java:98-109](file://src/main/java/com/keyagree/service/CryptoService.java#L98-L109)

## 详细组件分析

### HKDFUtil类分析

HKDFUtil类实现了标准的HKDF算法，包含两个主要方法：

#### 单密钥派生方法
- **方法**: `deriveKey(byte[] salt, byte[] ikm, String info, int length)`
- **功能**: 从给定的盐值、输入密钥材料和上下文信息派生指定长度的密钥
- **算法**: 使用SHA-256摘要函数和HMAC进行HKDF-Extract和HKDF-Expand

#### 多密钥集派生方法
- **方法**: `deriveKeySet(byte[] salt, byte[] ikm, String info)`
- **功能**: 派生三个用途不同的密钥
- **输出**: KeySet对象，包含加密密钥、HMAC密钥和IV

```mermaid
classDiagram
class HKDFUtil {
+deriveKey(salt, ikm, info, length) byte[]
+deriveKeySet(salt, ikm, info) KeySet
}
class KeySet {
-byte[] encryptionKey
-byte[] macKey
-byte[] iv
+getEncryptionKey() byte[]
+getMacKey() byte[]
+getIv() byte[]
}
HKDFUtil --> KeySet : "创建"
```

**图表来源**
- [HKDFUtil.java:47-69](file://src/main/java/com/keyagree/util/HKDFUtil.java#L47-L69)

**章节来源**
- [HKDFUtil.java:18-45](file://src/main/java/com/keyagree/util/HKDFUtil.java#L18-L45)

### CryptoService类分析

CryptoService是密钥协商的核心业务逻辑实现：

#### 密钥派生方法
- **方法**: `deriveSessionKeys(byte[] nonceA, byte[] nonceB, String sessionId)`
- **IKM组合**: `IKM = Nonce_A || Nonce_B`
- **Salt生成**: `Salt = Hash(SessionID_A)`
- **Info参数**: 来自CryptoConfig配置

#### 加密解密功能
- **AES-256-GCM**: 提供认证加密功能
- **HMAC-SHA256**: 提供消息认证码功能
- **随机数生成**: 使用SecureRandom确保密码学安全

```mermaid
flowchart TD
Start([开始密钥派生]) --> CombineIKM["组合IKM<br/>IKM = Nonce_A || Nonce_B"]
CombineIKM --> GenerateSalt["生成Salt<br/>Salt = Hash(SessionID)"]
GenerateSalt --> DeriveKeys["派生密钥集"]
DeriveKeys --> EncKey["K_enc = HKDF(salt, IKM, info + '-enc')<br/>32字节"]
DeriveKeys --> MacKey["K_mac = HKDF(salt, IKM, info + '-mac')<br/>32字节"]
DeriveKeys --> IvKey["K_iv = HKDF(salt, IKM, info + '-iv')<br/>12字节"]
EncKey --> End([返回KeySet])
MacKey --> End
IvKey --> End
```

**图表来源**
- [CryptoService.java:98-109](file://src/main/java/com/keyagree/service/CryptoService.java#L98-L109)
- [HKDFUtil.java:36-45](file://src/main/java/com/keyagree/util/HKDFUtil.java#L36-L45)

**章节来源**
- [CryptoService.java:98-109](file://src/main/java/com/keyagree/service/CryptoService.java#L98-L109)

### 控制器层分析

#### 发起方控制器
- **步骤1**: 生成随机参数并发送给响应方
- **步骤3**: 验证响应并派生会话密钥
- **步骤4**: 发送和验证密钥确认MAC

#### 响应方控制器
- **步骤2**: 验证发起方身份并生成响应
- **步骤4**: 验证发起方MAC并发送确认

**章节来源**
- [InitiatorController.java:93-165](file://src/main/java/com/keyagree/controller/InitiatorController.java#L93-L165)
- [ResponderController.java:33-133](file://src/main/java/com/keyagree/controller/ResponderController.java#L33-L133)

## HKDF算法实现详解

### 算法工作原理

HKDF算法分为两个阶段：

#### HKDF-Extract阶段
使用盐值和输入密钥材料通过HMAC计算派生原始密钥（PRK）：
```
PRK = HMAC-DRBG(salt, IKM)
```

#### HKDF-Expand阶段  
基于PRK和上下文信息info生成所需的密钥材料：
```
OKM = HKDF-Expand(PRK, info, L)
```

### 输入参数详解

#### 输入密钥材料（IKM）
在密钥协商场景中，IKM由双方的随机数组合而成：
- **Nonce_A**: 发起方生成的随机数
- **Nonce_B**: 响应方生成的随机数
- **IKM长度**: 通常为64字节（32字节 × 2）

#### 盐值（Salt）
盐值用于增加密钥的唯一性，防止不同会话使用相同的IKM时产生相同的密钥：
- **生成方式**: 对会话ID进行SHA-256哈希
- **作用**: 确保即使IKM相同，不同会话也会产生不同的密钥

#### 信息（Info）
上下文信息用于区分不同用途的密钥：
- **格式**: `"协议标识 + 后缀"`
- **示例**: `"KeyAgreement-RS-SIG v1-enc"`、`"KeyAgreement-RS-SIG v1-mac"`

### 密钥集结构

HKDFUtil.KeySet类定义了派生的密钥结构：

| 密钥类型 | 长度 | 用途 | HKDF后缀 |
|---------|------|------|----------|
| 加密密钥 | 32字节 | AES-256加密 | `-enc` |
| HMAC密钥 | 32字节 | 消息认证 | `-mac` |
| IV/Nonce | 12字节 | 初始化向量 | `-iv` |

**章节来源**
- [HKDFUtil.java:36-45](file://src/main/java/com/keyagree/util/HKDFUtil.java#L36-L45)
- [CryptoService.java:98-109](file://src/main/java/com/keyagree/service/CryptoService.java#L98-L109)

## 密钥派生安全性分析

### 随机性保证

#### Nonce生成
- 使用`java.security.SecureRandom`确保密码学安全的随机性
- 非常数长度（32字节）确保足够的熵值
- 每次会话重新生成，避免重复使用

#### Salt生成
- 基于会话ID的SHA-256哈希，确保每个会话的唯一性
- 即使IKM相同，不同的salt也会产生不同的密钥

### 防预测性

#### 预防措施
- **前向安全性**: 即使未来的Nonce被泄露，也不会影响过去的会话密钥
- **后向安全性**: 即使过去的密钥被泄露，也不会影响未来的会话
- **时间隔离**: 每个会话使用独立的salt和info参数

#### HKDF特性
- HKDF算法具有强大的抗预测性，即使输入材料部分可预测也能产生高质量的密钥
- 通过salt和info参数进一步增强安全性

### 密钥独立性

#### 独立性保证
- 不同用途的密钥通过不同的info后缀派生，确保相互独立
- 每个密钥的派生过程都是独立的，一个密钥的泄露不会影响其他密钥

#### 密钥分离
- 加密密钥与认证密钥完全分离
- IV与主密钥分离，支持独立的IV管理

### 安全威胁防护

#### 重放攻击防护
- 使用时间戳和序列号进行防重放检查
- 会话ID的唯一性确保攻击者无法重放旧的会话数据

#### 中间人攻击防护
- 数字签名验证确保通信双方的身份真实性
- 证书链验证确保公钥的可信性

**章节来源**
- [CryptoService.java:37-44](file://src/main/java/com/keyagree/service/CryptoService.java#L37-L44)
- [InitiatorController.java:129-131](file://src/main/java/com/keyagree/controller/InitiatorController.java#L129-L131)

## 配置参数说明

### 应用程序配置

| 参数名称 | 默认值 | 描述 | 安全影响 |
|---------|--------|------|----------|
| `t-max-seconds` | 300 | 时效检查最大时间差（秒） | 影响重放攻击防护强度 |
| `nonce-length` | 32 | Nonce长度（字节） | 影响随机性质量 |
| `session-ttl-multiplier` | 2 | 会话TTL倍数 | 影响会话生命周期管理 |
| `hkdf-info` | "KeyAgreement-RS-SIG v1" | HKDF协议标识 | 影响密钥用途区分 |

### 配置文件位置

配置参数位于`application.yml`文件中，可通过环境变量或外部配置文件覆盖。

**章节来源**
- [application.yml:19-25](file://src/main/resources/application.yml#L19-L25)
- [CryptoConfig.java:10-31](file://src/main/java/com/keyagree/config/CryptoConfig.java#L10-L31)

## 实际使用示例

### 密钥派生调用示例

以下展示了如何使用HKDF算法进行密钥派生：

```mermaid
sequenceDiagram
participant Service as CryptoService
participant HKDF as HKDFUtil
participant Config as CryptoConfig
Service->>Service : 组合Nonce_A和Nonce_B
Service->>Service : 计算SessionID的哈希值
Service->>Config : 获取hkdf_info配置
Service->>HKDF : deriveKeySet(salt, ikm, info)
HKDF->>HKDF : HKDF-Extract(salt, IKM)
HKDF->>HKDF : HKDF-Expand(info + '-enc')
HKDF->>HKDF : HKDF-Expand(info + '-mac')
HKDF->>HKDF : HKDF-Expand(info + '-iv')
HKDF-->>Service : 返回KeySet
Service-->>Service : 设置会话密钥
```

**图表来源**
- [CryptoService.java:98-109](file://src/main/java/com/keyagree/service/CryptoService.java#L98-L109)
- [HKDFUtil.java:36-45](file://src/main/java/com/keyagree/util/HKDFUtil.java#L36-L45)

### 会话密钥使用示例

#### 加密流程
1. 使用`encryptionKey`进行AES-256-GCM加密
2. 使用`iv`作为初始化向量
3. 结合AAD（附加认证数据）进行认证加密

#### 认证流程
1. 使用`macKey`计算消息认证码
2. 验证接收到的消息认证码
3. 确保消息的完整性和真实性

**章节来源**
- [CryptoService.java:137-174](file://src/main/java/com/keyagree/service/CryptoService.java#L137-L174)
- [CryptoService.java:114-132](file://src/main/java/com/keyagree/service/CryptoService.java#L114-L132)

## 故障排除指南

### 常见问题及解决方案

#### 密钥派生失败
**症状**: `KEY_DERIVATION_FAILED`异常
**可能原因**:
- Nonce长度不符合要求
- 会话ID格式错误
- HKDF配置参数不正确

**解决方法**:
1. 检查`nonce-length`配置是否为32
2. 验证会话ID的生成和传递
3. 确认`hkdf-info`配置的一致性

#### 密钥确认失败
**症状**: `MAC_VERIFICATION_FAILED`异常
**可能原因**:
- 密钥不匹配
- MAC计算错误
- 会话状态不正确

**解决方法**:
1. 确认双方使用相同的密钥材料
2. 验证MAC计算使用的字符串常量
3. 检查会话状态转换流程

#### 证书验证失败
**症状**: `CERTIFICATE_INVALID`异常
**可能原因**:
- 证书链不完整
- 证书过期
- 私钥不匹配

**解决方法**:
1. 检查证书文件的正确性
2. 验证证书的有效期
3. 确认私钥与公钥的匹配关系

**章节来源**
- [InitiatorController.java:159-164](file://src/main/java/com/keyagree/controller/InitiatorController.java#L159-L164)
- [ResponderController.java:127-132](file://src/main/java/com/keyagree/controller/ResponderController.java#L127-L132)

## 结论

本项目的HKDF密钥派生算法实现具有以下特点：

### 安全性优势
- 采用标准的HKDF算法，经过密码学验证
- 使用强随机数生成器确保密钥材料的随机性
- 通过salt和info参数增强密钥的唯一性和安全性
- 实现了完整的密钥生命周期管理

### 架构设计优势
- 清晰的分层架构，职责分离明确
- 完整的错误处理和异常管理
- 支持扩展的配置管理
- 提供完整的API接口

### 实际应用价值
- 适用于需要安全密钥协商的场景
- 支持高并发的会话管理
- 提供灵活的密钥使用模式
- 具备良好的性能和可维护性

该实现为密钥协商系统提供了坚实的安全基础，能够有效保护通信数据的机密性和完整性。