# 请求响应DTO

<cite>
**本文引用的文件**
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
- [InitiatorController.java](file://src/main/java/com/keyagree/controller/InitiatorController.java)
- [ResponderController.java](file://src/main/java/com/keyagree/controller/ResponderController.java)
- [SessionController.java](file://src/main/java/com/keyagree/controller/SessionController.java)
</cite>

## 目录
1. [简介](#简介)
2. [项目结构](#项目结构)
3. [核心组件](#核心组件)
4. [架构总览](#架构总览)
5. [详细组件分析](#详细组件分析)
6. [依赖关系分析](#依赖关系分析)
7. [性能与安全考量](#性能与安全考量)
8. [故障排查指南](#故障排查指南)
9. [结论](#结论)
10. [附录：API调用示例与数据流](#附录api调用示例与数据流)

## 简介
本文件系统性梳理密钥协商协议中使用的各类DTO（数据传输对象），覆盖步骤1至步骤4的请求/响应DTO以及加密通信阶段的加解密请求/响应DTO。文档从设计目的、字段语义、JSON序列化格式、字段校验规则、API调用示例、数据流转过程、DTO间依赖关系与错误处理等方面进行深入解析，帮助开发者快速理解并正确使用这些DTO。

## 项目结构
- DTO位于包路径：src/main/java/com/keyagree/dto
- 控制器位于包路径：src/main/java/com/keyagree/controller
- 本节为概览性说明，不直接分析具体文件，故不附“章节来源”

```mermaid
graph TB
subgraph "DTO层"
S1R["Step1Request"]
S1Re["Step1Response"]
S2R["Step2Request"]
S2Re["Step2Response"]
S3R["Step3Request"]
S3Re["Step3Response"]
S4R["Step4Request"]
S4Re["Step4Response"]
ER["EncryptRequest"]
ERe["EncryptResponse"]
DR["DecryptRequest"]
DRe["DecryptResponse"]
end
subgraph "控制器层"
InitC["InitiatorController"]
RespC["ResponderController"]
SesC["SessionController"]
end
InitC --> S1Re
InitC --> S3Re
InitC --> S4Re
RespC --> S2Re
RespC --> S4Re
SesC --> ERe
SesC --> DRe
```

## 核心组件
本节对各DTO逐一进行结构与用途说明，并给出JSON序列化格式与校验规则。

- 步骤1
  - Step1Request：发起方生成初始参数，构造明文并签名，返回给响应方
  - Step1Response：发起方返回自身证书、签名后的载荷与签名
- 步骤2
  - Step2Request：响应方接收发起方信息，进行证书与签名验证，生成自身参数
  - Step2Response：响应方返回自身证书、签名后的载荷与签名
- 步骤3
  - Step3Request：发起方接收响应方信息，验证证书与签名，绑定参数并派生会话密钥
  - Step3Response：发起方返回会话状态与消息
- 步骤4
  - Step4Request：双方交换密钥确认MAC
  - Step4Response：双方返回确认结果与状态
- 加密通信
  - EncryptRequest/Response：会话激活后进行加解密操作
  - DecryptRequest/Response：会话激活后进行加解密操作

**章节来源**
- [Step1Request.java:1-34](file://src/main/java/com/keyagree/dto/Step1Request.java#L1-L34)
- [Step1Response.java:1-32](file://src/main/java/com/keyagree/dto/Step1Response.java#L1-L32)
- [Step2Request.java:1-38](file://src/main/java/com/keyagree/dto/Step2Request.java#L1-L38)
- [Step2Response.java:1-35](file://src/main/java/com/keyagree/dto/Step2Response.java#L1-L35)
- [Step3Request.java:1-38](file://src/main/java/com/keyagree/dto/Step3Request.java#L1-L38)
- [Step3Response.java:1-19](file://src/main/java/com/keyagree/dto/Step3Response.java#L1-L19)
- [Step4Request.java:1-20](file://src/main/java/com/keyagree/dto/Step4Request.java#L1-L20)
- [Step4Response.java:1-25](file://src/main/java/com/keyagree/dto/Step4Response.java#L1-L25)
- [EncryptRequest.java:1-17](file://src/main/java/com/keyagree/dto/EncryptRequest.java#L1-L17)
- [EncryptResponse.java:1-22](file://src/main/java/com/keyagree/dto/EncryptResponse.java#L1-L22)
- [DecryptRequest.java:1-24](file://src/main/java/com/keyagree/dto/DecryptRequest.java#L1-L24)
- [DecryptResponse.java:1-19](file://src/main/java/com/keyagree/dto/DecryptResponse.java#L1-L19)

## 架构总览
下图展示控制器如何使用各DTO进行密钥协商与加密通信：

```mermaid
sequenceDiagram
participant Client as "客户端"
participant Initiator as "发起方控制器"
participant Responder as "响应方控制器"
participant Session as "会话控制器"
Client->>Initiator : POST /api/initiator/step1
Initiator-->>Client : Step1Response
Client->>Responder : POST /api/responder/step2 (携带Step1Request)
Responder-->>Client : Step2Response
Client->>Initiator : POST /api/initiator/step3 (携带Step3Request)
Initiator-->>Client : Step3Response
Client->>Initiator : POST /api/initiator/step4/confirm (携带Step4Request)
Initiator-->>Client : Step4Response
Client->>Responder : POST /api/responder/step4/verify (携带Step4Request)
Responder-->>Client : Step4Response
Client->>Session : POST /api/session/encrypt (携带EncryptRequest)
Session-->>Client : EncryptResponse
Client->>Session : POST /api/session/decrypt (携带DecryptRequest)
Session-->>Client : DecryptResponse
```

**图表来源**
- [InitiatorController.java:35-87](file://src/main/java/com/keyagree/controller/InitiatorController.java#L35-L87)
- [ResponderController.java:33-133](file://src/main/java/com/keyagree/controller/ResponderController.java#L33-L133)
- [SessionController.java:29-140](file://src/main/java/com/keyagree/controller/SessionController.java#L29-L140)

## 详细组件分析

### 步骤1：Step1Request 与 Step1Response
- 设计目的
  - 发起方生成新鲜参数（Nonce_A、时间戳、会话ID），构造明文并签名，向响应方发起协商。
- 字段含义
  - Step1Request
    - cert：发起方证书（Base64）
    - payload.nonce：Nonce_A（Base64）
    - payload.timestamp：发起时间戳
    - payload.sessionId：会话ID
    - signature：对明文的签名（Base64）
  - Step1Response
    - cert：发起方证书（Base64）
    - payload.nonce：Nonce_A（Base64）
    - payload.timestamp：发起时间戳
    - payload.sessionId：会话ID
    - signature：对明文的签名（Base64）
- JSON序列化格式
  - Step1Request：包含顶层字段与嵌套payload对象；payload内含nonce、timestamp、sessionId
  - Step1Response：结构与请求一致，用于返回
- 字段校验规则
  - 所有关键字段均标注非空校验，违反将触发参数校验异常
- 依赖关系
  - 由控制器生成并返回，不依赖其他DTO
- 错误处理
  - 控制器捕获异常并抛出统一业务异常

**章节来源**
- [Step1Request.java:1-34](file://src/main/java/com/keyagree/dto/Step1Request.java#L1-L34)
- [Step1Response.java:1-32](file://src/main/java/com/keyagree/dto/Step1Response.java#L1-L32)
- [InitiatorController.java:35-87](file://src/main/java/com/keyagree/controller/InitiatorController.java#L35-L87)

### 步骤2：Step2Request 与 Step2Response
- 设计目的
  - 响应方验证发起方身份与参数完整性，生成Nonce_B与时间戳，返回自身证书与签名
- 字段含义
  - Step2Request
    - cert：响应方证书（Base64）
    - payload.nonceA：来自发起方的Nonce_A（Base64）
    - payload.nonceB：响应方Nonce_B（Base64）
    - payload.timestamp：响应时间戳
    - payload.sessionId：会话ID
    - signature：对明文的签名（Base64）
  - Step2Response
    - 结构与请求一致，用于返回
- JSON序列化格式
  - 包含顶层字段与嵌套payload对象；payload内含nonceA、nonceB、timestamp、sessionId
- 字段校验规则
  - 所有关键字段均标注非空校验
- 依赖关系
  - 由控制器接收请求并返回响应，不依赖其他DTO
- 错误处理
  - 控制器进行证书验证、签名验证、重放与时效检查

**章节来源**
- [Step2Request.java:1-38](file://src/main/java/com/keyagree/dto/Step2Request.java#L1-L38)
- [Step2Response.java:1-35](file://src/main/java/com/keyagree/dto/Step2Response.java#L1-L35)
- [ResponderController.java:33-133](file://src/main/java/com/keyagree/controller/ResponderController.java#L33-L133)

### 步骤3：Step3Request 与 Step3Response
- 设计目的
  - 发起方验证响应方身份与参数，绑定Nonce_B与时间戳，派生会话密钥（加密密钥、MAC密钥、IV）
- 字段含义
  - Step3Request
    - cert：响应方证书（Base64）
    - payload.nonceA：Nonce_A（Base64）
    - payload.nonceB：Nonce_B（Base64）
    - payload.timestamp：响应时间戳
    - payload.sessionId：会话ID
    - signature：对明文的签名（Base64）
  - Step3Response
    - sessionId：会话ID
    - status：状态（如 KEY_DERIVED）
    - message：描述信息
- JSON序列化格式
  - Step3Request：包含顶层字段与嵌套payload对象；payload内含nonceA、nonceB、timestamp、sessionId
  - Step3Response：包含sessionId、status、message
- 字段校验规则
  - 所有关键字段均标注非空校验
- 依赖关系
  - 由控制器接收请求并返回响应，内部依赖会话服务与密钥派生工具
- 错误处理
  - 控制器进行证书验证、签名验证、Nonce绑定、时效检查与密钥派生

**章节来源**
- [Step3Request.java:1-38](file://src/main/java/com/keyagree/dto/Step3Request.java#L1-L38)
- [Step3Response.java:1-19](file://src/main/java/com/keyagree/dto/Step3Response.java#L1-L19)
- [InitiatorController.java:93-165](file://src/main/java/com/keyagree/controller/InitiatorController.java#L93-L165)

### 步骤4：Step4Request 与 Step4Response
- 设计目的
  - 双方交换密钥确认MAC，完成密钥协商的最终确认
- 字段含义
  - Step4Request
    - sessionId：会话ID
    - mac：MAC值（Base64）
    - confirmId：确认标识（如 confirm_A 或 confirm_B）
  - Step4Response
    - sessionId：会话ID
    - mac：MAC值（Base64）
    - confirmId：确认标识
    - status：状态（如 CONFIRM_SENT、CONFIRMED、ACTIVE）
    - message：描述信息
- JSON序列化格式
  - Step4Request：包含sessionId、mac、confirmId
  - Step4Response：包含sessionId、mac、confirmId、status、message
- 字段校验规则
  - 所有关键字段均标注非空校验
- 依赖关系
  - 由控制器进行MAC验证与状态更新，不依赖其他DTO
- 错误处理
  - 控制器进行MAC验证与状态转换

**章节来源**
- [Step4Request.java:1-20](file://src/main/java/com/keyagree/dto/Step4Request.java#L1-L20)
- [Step4Response.java:1-25](file://src/main/java/com/keyagree/dto/Step4Response.java#L1-L25)
- [InitiatorController.java:170-240](file://src/main/java/com/keyagree/controller/InitiatorController.java#L170-L240)
- [ResponderController.java:138-176](file://src/main/java/com/keyagree/controller/ResponderController.java#L138-L176)

### 加密通信：EncryptRequest/Response 与 DecryptRequest/Response
- 设计目的
  - 在会话激活后进行加解密操作，确保机密性与完整性
- 字段含义
  - EncryptRequest
    - sessionId：会话ID
    - plaintext：明文数据（Base64）
  - EncryptResponse
    - sessionId：会话ID
    - seq：序列号
    - ciphertext：密文（IV + 密文，Base64）
    - tag：认证标签（Base64）
  - DecryptRequest
    - sessionId：会话ID
    - seq：序列号
    - ciphertext：密文（IV + 密文，Base64）
    - tag：认证标签（Base64）
  - DecryptResponse
    - sessionId：会话ID
    - seq：序列号
    - plaintext：明文（Base64）
- JSON序列化格式
  - EncryptRequest：包含sessionId、plaintext
  - EncryptResponse：包含sessionId、seq、ciphertext、tag
  - DecryptRequest：包含sessionId、seq、ciphertext、tag
  - DecryptResponse：包含sessionId、seq、plaintext
- 字段校验规则
  - 所有关键字段均标注非空校验
- 依赖关系
  - 由会话控制器进行序列号管理、AAD构造、加解密与标签分离
- 错误处理
  - 控制器进行会话状态检查、序列号校验与异常捕获

**章节来源**
- [EncryptRequest.java:1-17](file://src/main/java/com/keyagree/dto/EncryptRequest.java#L1-L17)
- [EncryptResponse.java:1-22](file://src/main/java/com/keyagree/dto/EncryptResponse.java#L1-L22)
- [DecryptRequest.java:1-24](file://src/main/java/com/keyagree/dto/DecryptRequest.java#L1-L24)
- [DecryptResponse.java:1-19](file://src/main/java/com/keyagree/dto/DecryptResponse.java#L1-L19)
- [SessionController.java:29-140](file://src/main/java/com/keyagree/controller/SessionController.java#L29-L140)

## 依赖关系分析
- DTO之间无直接依赖，均为独立数据载体
- 控制器通过DTO与服务层交互，形成如下依赖链：
  - InitiatorController → Step1Response/Step3Response/Step4Response
  - ResponderController → Step2Response/Step4Response
  - SessionController → EncryptResponse/DecryptResponse
- 会话状态贯穿各步骤，控制器根据状态进行分支处理

```mermaid
classDiagram
class Step1Request
class Step1Response
class Step2Request
class Step2Response
class Step3Request
class Step3Response
class Step4Request
class Step4Response
class EncryptRequest
class EncryptResponse
class DecryptRequest
class DecryptResponse
class InitiatorController
class ResponderController
class SessionController
InitiatorController --> Step1Response : "返回"
InitiatorController --> Step3Response : "返回"
InitiatorController --> Step4Response : "返回"
ResponderController --> Step2Response : "返回"
ResponderController --> Step4Response : "返回"
SessionController --> EncryptResponse : "返回"
SessionController --> DecryptResponse : "返回"
```

**图表来源**
- [InitiatorController.java:35-240](file://src/main/java/com/keyagree/controller/InitiatorController.java#L35-L240)
- [ResponderController.java:33-176](file://src/main/java/com/keyagree/controller/ResponderController.java#L33-L176)
- [SessionController.java:29-140](file://src/main/java/com/keyagree/controller/SessionController.java#L29-L140)

## 性能与安全考量
- Base64编码
  - 所有二进制字段（证书、签名、密文、标签等）均采用Base64编码，便于HTTP传输与JSON序列化
- 参数校验
  - 使用注解实现非空校验，减少无效请求进入后续处理
- 安全要点
  - 时间戳与时效检查防止重放攻击
  - 证书验证与签名验证确保身份可信
  - HMAC用于密钥确认，防止中间人篡改
  - GCM模式下，认证标签与密文组合保证机密性与完整性
- 性能建议
  - 合理设置会话TTL，避免过长导致资源占用
  - 对频繁加解密场景，注意序列号递增与AAD构造的开销

## 故障排查指南
- 常见错误类型与定位
  - 证书无效：检查证书链与格式
  - 签名无效：核对明文构造与签名算法
  - Nonce不匹配：核对发起方与响应方参数一致性
  - 重放攻击：检查会话ID是否已使用
  - MAC校验失败：核对密钥与确认标识
  - 会话未激活：确认密钥协商已完成且状态为ACTIVE
- 排查步骤
  - 查看控制器日志与异常栈
  - 核对DTO字段与JSON格式
  - 验证会话状态与序列号
- 异常处理
  - 控制器统一抛出业务异常，便于前端识别与提示

**章节来源**
- [InitiatorController.java:83-86](file://src/main/java/com/keyagree/controller/InitiatorController.java#L83-L86)
- [InitiatorController.java:159-164](file://src/main/java/com/keyagree/controller/InitiatorController.java#L159-L164)
- [ResponderController.java:127-132](file://src/main/java/com/keyagree/controller/ResponderController.java#L127-L132)
- [SessionController.java:80-85](file://src/main/java/com/keyagree/controller/SessionController.java#L80-L85)

## 结论
本文系统梳理了密钥协商协议中使用的全部DTO，明确了各步骤请求/响应的结构、字段语义、JSON格式与校验规则，并结合控制器实现展示了完整的数据流转过程。通过严格的参数校验、证书与签名验证、MAC确认与会话状态管理，系统在保证安全性的同时提供了清晰的API接口与错误处理机制。建议在实际集成时严格遵循DTO定义与控制器行为，确保端到端通信的安全与稳定。

## 附录：API调用示例与数据流
- 步骤1：发起方生成并返回
  - 请求：POST /api/initiator/step1
  - 返回：Step1Response（包含cert、payload、signature）
- 步骤2：响应方验证并返回
  - 请求：POST /api/responder/step2（Body：Step1Request）
  - 返回：Step2Response（包含cert、payload、signature）
- 步骤3：发起方验证并派生密钥
  - 请求：POST /api/initiator/step3（Body：Step3Request）
  - 返回：Step3Response（包含sessionId、status、message）
- 步骤4：密钥确认
  - 发起方发送确认：POST /api/initiator/step4/confirm（Body：Step4Request）
  - 响应方验证并回执：POST /api/responder/step4/verify（Body：Step4Request）
- 加密通信
  - 加密：POST /api/session/encrypt（Body：EncryptRequest）
  - 解密：POST /api/session/decrypt（Body：DecryptRequest）

```mermaid
flowchart TD
A["开始：准备会话"] --> B["步骤1：发起方生成参数并签名"]
B --> C["步骤2：响应方验证并返回参数"]
C --> D["步骤3：发起方验证并派生会话密钥"]
D --> E["步骤4：双方交换密钥确认MAC"]
E --> F["会话激活：准备加解密"]
F --> G["加密：发送明文Base64"]
G --> H["解密：接收密文与标签Base64"]
H --> I["结束：关闭会话"]
```

**图表来源**
- [InitiatorController.java:35-240](file://src/main/java/com/keyagree/controller/InitiatorController.java#L35-L240)
- [ResponderController.java:33-176](file://src/main/java/com/keyagree/controller/ResponderController.java#L33-L176)
- [SessionController.java:29-140](file://src/main/java/com/keyagree/controller/SessionController.java#L29-L140)