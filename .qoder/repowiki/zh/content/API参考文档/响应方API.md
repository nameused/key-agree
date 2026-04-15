# 响应方API

<cite>
**本文引用的文件**
- [src\main\java\com\keyagree\controller\ResponderController.java](file://src\main\java\com\keyagree\controller\ResponderController.java)
- [src\main\java\com\keyagree\dto\Step1Request.java](file://src\main\java\com\keyagree\dto\Step1Request.java)
- [src\main\java\com\keyagree\dto\Step1Response.java](file://src\main\java\com\keyagree\dto\Step1Response.java)
- [src\main\java\com\keyagree\dto\Step2Request.java](file://src\main\java\com\keyagree\dto\Step2Request.java)
- [src\main\java\com\keyagree\dto\Step2Response.java](file://src\main\java\com\keyagree\dto\Step2Response.java)
- [src\main\java\com\keyagree\dto\Step3Request.java](file://src\main\java\com\keyagree\dto\Step3Request.java)
- [src\main\java\com\keyagree\dto\Step3Response.java](file://src\main\java\com\keyagree\dto\Step3Response.java)
- [src\main\java\com\keyagree\dto\Step4Request.java](file://src\main\java\com\keyagree\dto\Step4Request.java)
- [src\main\java\com\keyagree\dto\Step4Response.java](file://src\main\java\com\keyagree\dto\Step4Response.java)
- [src\main\java\com\keyagree\model\Session.java](file://src\main\java\com\keyagree\model\Session.java)
- [src\main\java\com\keyagree\service\SessionService.java](file://src\main\java\com\keyagree\service\SessionService.java)
- [src\main\java\com\keyagree\service\CryptoService.java](file://src\main\java\com\keyagree\service\CryptoService.java)
- [src\main\java\com\keyagree\config\CryptoConfig.java](file://src\main\java\com\keyagree\config\CryptoConfig.java)
- [src\main\java\com\keyagree\util\HKDFUtil.java](file://src\main\java\com\keyagree\util\HKDFUtil.java)
- [src\main\java\com\keyagree\exception\KeyAgreementException.java](file://src\main\java\com\keyagree\exception\KeyAgreementException.java)
- [test-api.http](file://test-api.http)
</cite>

## 目录
1. [简介](#简介)
2. [项目结构](#项目结构)
3. [核心组件](#核心组件)
4. [架构总览](#架构总览)
5. [详细组件分析](#详细组件分析)
6. [依赖关系分析](#依赖关系分析)
7. [性能考虑](#性能考虑)
8. [故障排查指南](#故障排查指南)
9. [结论](#结论)
10. [附录](#附录)

## 简介
本文件为响应方密钥协商API的权威参考文档，聚焦于响应方控制器提供的两个关键端点：
- POST /api/responder/step2：响应密钥协商请求，完成证书与签名验证、防重放与时效校验、会话初始化、响应参数生成与签名，并同步派生会话密钥。
- POST /api/responder/step4/verify：接收发起方的密钥确认消息，验证其MAC，计算并返回自身的MAC确认，完成密钥确认阶段。

文档将逐项说明HTTP方法、URL模式、请求参数、响应数据结构、错误码说明，并给出与发起方API的对应关系、参数传递机制与状态同步逻辑，同时提供可直接复用的调用示例与调试建议。

## 项目结构
响应方API位于控制器层，配合DTO模型、会话管理、密码学服务与配置模块协同工作。整体采用分层架构：
- 控制器层：暴露REST接口，编排业务流程
- DTO层：定义请求/响应的数据契约
- 服务层：会话管理、密码学操作
- 配置层：密码学参数与策略
- 工具层：HKDF密钥派生工具

```mermaid
graph TB
RC["ResponderController<br/>响应方控制器"] --> CS["CryptoService<br/>密码学服务"]
RC --> SS["SessionService<br/>会话服务"]
RC --> CC["CryptoConfig<br/>密码学配置"]
SS --> RT["RedisTemplate<br/>会话存储"]
CS --> HK["HKDFUtil<br/>HKDF工具"]
RC --> D1["Step2Request/Response<br/>步骤2 DTO"]
RC --> D2["Step4Request/Response<br/>步骤4 DTO"]
RC --> S["Session<br/>会话模型"]
```

图表来源
- [src\main\java\com\keyagree\controller\ResponderController.java:22-177](file://src\main\java\com\keyagree\controller\ResponderController.java#L22-L177)
- [src\main\java\com\keyagree\service\SessionService.java:16-141](file://src\main\java\com\keyagree\service\SessionService.java#L16-L141)
- [src\main\java\com\keyagree\service\CryptoService.java:21-190](file://src\main\java\com\keyagree\service\CryptoService.java#L21-L190)
- [src\main\java\com\keyagree\config\CryptoConfig.java:10-31](file://src\main\java\com\keyagree\config\CryptoConfig.java#L10-L31)
- [src\main\java\com\keyagree\util\HKDFUtil.java:7-71](file://src\main\java\com\keyagree\util\HKDFUtil.java#L7-L71)
- [src\main\java\com\keyagree\model\Session.java:8-80](file://src\main\java\com\keyagree\model\Session.java#L8-L80)

章节来源
- [src\main\java\com\keyagree\controller\ResponderController.java:18-22](file://src\main\java\com\keyagree\controller\ResponderController.java#L18-L22)
- [src\main\java\com\keyagree\service\SessionService.java:16-37](file://src\main\java\com\keyagree\service\SessionService.java#L16-L37)
- [src\main\java\com\keyagree\service\CryptoService.java:21-109](file://src\main\java\com\keyagree\service\CryptoService.java#L21-L109)

## 核心组件
- 响应方控制器：实现步骤2与步骤4的业务逻辑，负责参数校验、证书与签名验证、会话状态更新、密钥派生与响应构造。
- 会话服务：基于Redis进行会话持久化、防重放检查、时效校验与状态验证。
- 密码学服务：提供签名/验签、哈希、HMAC、AES-GCM加解密、Nonce生成与HKDF密钥派生。
- 会话模型：承载会话ID、双方Nonce、时间戳、密钥材料、状态与过期时间等。
- DTO模型：严格定义请求/响应字段，确保跨节点一致的数据交换格式。

章节来源
- [src\main\java\com\keyagree\controller\ResponderController.java:24-27](file://src\main\java\com\keyagree\controller\ResponderController.java#L24-L27)
- [src\main\java\com\keyagree\model\Session.java:12-55](file://src\main\java\com\keyagree\model\Session.java#L12-L55)
- [src\main\java\com\keyagree\service\SessionService.java:27-124](file://src\main\java\com\keyagree\service\SessionService.java#L27-L124)
- [src\main\java\com\keyagree\service\CryptoService.java:56-132](file://src\main\java\com\keyagree\service\CryptoService.java#L56-L132)

## 架构总览
响应方API在密钥协商协议中的职责：
- 步骤2：接收发起方的协商请求，验证其证书与签名，校验会话ID未被使用且时间戳有效，创建会话并生成Nonce_B与时间戳B，对响应载荷进行签名，同时派生会话密钥（加密密钥、MAC密钥、IV）。
- 步骤4：接收发起方的MAC确认，验证其MAC，计算自身MAC确认并返回，标记会话为已确认。

```mermaid
sequenceDiagram
participant Init as "发起方"
participant Resp as "响应方"
participant SecSvc as "会话服务"
participant Crypto as "密码学服务"
Init->>Resp : "POST /api/responder/step2"<br/>携带证书、载荷与签名
Resp->>Crypto : "验证证书有效性"
Resp->>Crypto : "验签(发起方载荷)"
Resp->>SecSvc : "检查会话ID是否已使用"
Resp->>SecSvc : "校验时间戳时效"
Resp->>SecSvc : "保存会话(INITIATED)"
Resp->>Crypto : "生成Nonce_B与时间戳B"
Resp->>Crypto : "派生会话密钥(K_enc,K_mac,K_iv)"
Resp->>SecSvc : "更新会话(RESPONDED)"
Resp-->>Init : "返回证书、载荷(含Nonce_A/B)与签名"
Init->>Resp : "POST /api/responder/step4/verify"<br/>携带会话ID与MAC_A
Resp->>SecSvc : "获取并校验会话状态"
Resp->>Crypto : "验证MAC_A=HMAC(K_mac,'confirm_A')"
Resp->>Crypto : "计算MAC_B=HMAC(K_mac,'confirm_B')"
Resp->>SecSvc : "更新会话(CONFIRMED)"
Resp-->>Init : "返回会话ID、MAC_B、确认标识与状态"
```

图表来源
- [src\main\java\com\keyagree\controller\ResponderController.java:33-133](file://src\main\java\com\keyagree\controller\ResponderController.java#L33-L133)
- [src\main\java\com\keyagree\controller\ResponderController.java:138-176](file://src\main\java\com\keyagree\controller\ResponderController.java#L138-L176)
- [src\main\java\com\keyagree\service\SessionService.java:94-124](file://src\main\java\com\keyagree\service\SessionService.java#L94-L124)
- [src\main\java\com\keyagree\service\CryptoService.java:114-132](file://src\main\java\com\keyagree\service\CryptoService.java#L114-L132)

## 详细组件分析

### 端点：POST /api/responder/step2（响应密钥协商）
- HTTP方法：POST
- URL模式：/api/responder/step2
- 请求体类型：application/json
- 请求参数（Step1Request）：
  - cert：发起方证书（Base64编码），必填
  - payload.nonce：发起方Nonce_A（Base64编码），必填
  - payload.timestamp：发起方时间戳A，必填
  - payload.sessionId：会话ID_A，必填
  - signature：对发起方载荷的签名（Base64编码），必填
- 响应体类型：application/json
- 响应参数（Step2Response）：
  - cert：响应方证书（Base64编码）
  - payload.nonceA：发起方Nonce_A（Base64编码）
  - payload.nonceB：响应方Nonce_B（Base64编码）
  - payload.timestamp：响应方时间戳B
  - payload.sessionId：会话ID_A
  - signature：对响应方载荷的签名（Base64编码）

处理流程要点：
- 证书验证：使用证书服务校验发起方证书有效性
- 签名验证：对标准化后的发起方载荷进行哈希与验签
- 防重放与时效：检查会话ID是否已使用；校验时间戳与最大允许偏差
- 会话初始化：创建会话记录，设置状态为INITIATED
- 参数生成：生成Nonce_B与时间戳B
- 响应签名：对标准化后的响应载荷进行签名
- 密钥派生：使用HKDF从双方Nonce与会话ID派生会话密钥集
- 状态更新：更新会话状态为RESPONDED

```mermaid
flowchart TD
Start(["进入 /api/responder/step2"]) --> VerifyCert["验证发起方证书"]
VerifyCert --> VerifySig["验签发起方载荷"]
VerifySig --> ReplayCheck["检查会话ID是否已使用"]
ReplayCheck --> TimeCheck["校验时间戳时效"]
TimeCheck --> SaveSession["保存会话(INITIATED)"]
SaveSession --> GenNonceB["生成Nonce_B与时间戳B"]
GenNonceB --> DeriveKeys["派生会话密钥(K_enc,K_mac,K_iv)"]
DeriveKeys --> UpdateSession["更新会话(RESPONDED)"]
UpdateSession --> SignResp["对响应载荷签名"]
SignResp --> BuildResp["构建响应对象"]
BuildResp --> End(["返回响应"])
```

图表来源
- [src\main\java\com\keyagree\controller\ResponderController.java:37-125](file://src\main\java\com\keyagree\controller\ResponderController.java#L37-L125)
- [src\main\java\com\keyagree\service\SessionService.java:27-71](file://src\main\java\com\keyagree\service\SessionService.java#L27-L71)
- [src\main\java\com\keyagree\service\CryptoService.java:98-109](file://src\main\java\com\keyagree\service\CryptoService.java#L98-L109)

章节来源
- [src\main\java\com\keyagree\controller\ResponderController.java:33-133](file://src\main\java\com\keyagree\controller\ResponderController.java#L33-L133)
- [src\main\java\com\keyagree\dto\Step1Request.java:7-34](file://src\main\java\com\keyagree\dto\Step1Request.java#L7-L34)
- [src\main\java\com\keyagree\dto\Step2Response.java:8-35](file://src\main\java\com\keyagree\dto\Step2Response.java#L8-L35)
- [src\main\java\com\keyagree\service\SessionService.java:94-103](file://src\main\java\com\keyagree\service\SessionService.java#L94-L103)
- [src\main\java\com\keyagree\service\CryptoService.java:98-109](file://src\main\java\com\keyagree\service\CryptoService.java#L98-L109)

### 端点：POST /api/responder/step4/verify（验证MAC并响应确认）
- HTTP方法：POST
- URL模式：/api/responder/step4/verify
- 请求体类型：application/json
- 请求参数（Step4Request）：
  - sessionId：会话ID，必填
  - mac：发起方MAC_A（Base64编码），必填
  - confirmId：确认标识，通常为"confirm_A"
- 响应体类型：application/json
- 响应参数（Step4Response）：
  - sessionId：会话ID
  - mac：响应方MAC_B（Base64编码）
  - confirmId：确认标识，通常为"confirm_B"
  - status：状态，如"CONFIRMED"
  - message：提示信息，如"密钥确认成功"

处理流程要点：
- 会话校验：通过会话ID获取并校验会话状态、是否过期、是否已关闭
- MAC验证：使用会话的MAC密钥验证发起方MAC_A
- 确认响应：计算自身MAC_B并返回
- 状态更新：将会话状态更新为CONFIRMED

```mermaid
sequenceDiagram
participant Init as "发起方"
participant Resp as "响应方"
participant SecSvc as "会话服务"
participant Crypto as "密码学服务"
Init->>Resp : "POST /api/responder/step4/verify"<br/>sessionId, mac, confirmId
Resp->>SecSvc : "validateAndGetSession(sessionId)"
SecSvc-->>Resp : "返回会话或抛出异常"
Resp->>Crypto : "verifyHmac(K_mac, 'confirm_A', mac)"
Crypto-->>Resp : "验证结果"
Resp->>Crypto : "calculateHmac(K_mac, 'confirm_B')"
Resp->>SecSvc : "更新会话状态为CONFIRMED"
Resp-->>Init : "返回sessionId, macB, confirmId='confirm_B', status='CONFIRMED'"
```

图表来源
- [src\main\java\com\keyagree\controller\ResponderController.java:138-176](file://src\main\java\com\keyagree\controller\ResponderController.java#L138-L176)
- [src\main\java\com\keyagree\service\SessionService.java:108-124](file://src\main\java\com\keyagree\service\SessionService.java#L108-L124)
- [src\main\java\com\keyagree\service\CryptoService.java:114-132](file://src\main\java\com\keyagree\service\CryptoService.java#L114-L132)

章节来源
- [src\main\java\com\keyagree\controller\ResponderController.java:138-176](file://src\main\java\com\keyagree\controller\ResponderController.java#L138-L176)
- [src\main\java\com\keyagree\dto\Step4Request.java:7-20](file://src\main\java\com\keyagree\dto\Step4Request.java#L7-L20)
- [src\main\java\com\keyagree\dto\Step4Response.java:8-25](file://src\main\java\com\keyagree\dto\Step4Response.java#L8-L25)
- [src\main\java\com\keyagree\service\SessionService.java:108-124](file://src\main\java\com\keyagree\service\SessionService.java#L108-L124)
- [src\main\java\com\keyagree\service\CryptoService.java:114-132](file://src\main\java\com\keyagree\service\CryptoService.java#L114-L132)

### 与发起方API的对应关系与参数传递机制
- 对应关系
  - 发起方步骤1（/api/initiator/step1）与响应方步骤2（/api/responder/step2）：发起方发送包含Nonce_A、时间戳A与会话ID_A的请求，响应方验证后返回包含Nonce_A、Nonce_B、时间戳B与会话ID_A的响应。
  - 发起方步骤3（/api/initiator/step3）与响应方步骤3（/api/responder/step3）：发起方验证响应并派生密钥，响应方在步骤2中同步派生密钥。
  - 发起方步骤4确认（/api/initiator/step4/confirm）与响应方步骤4验证（/api/responder/step4/verify）：发起方发送MAC_A，响应方验证后计算并返回MAC_B，双方完成密钥确认。
- 参数传递机制
  - 证书与签名：双方均使用证书链与RSA-SHA256签名，保证身份与完整性。
  - Nonce与时间戳：双方各自生成Nonce并携带时间戳，用于防重放与时效控制。
  - 会话ID：双方使用同一会话ID贯穿全流程，便于状态同步与密钥派生。
- 状态同步
  - 会话状态枚举：INITIATED → RESPONDED → KEY_DERIVED → CONFIRMED → ACTIVE → CLOSED
  - 防重放：通过Redis集合记录已使用的会话ID，并设置TTL
  - 时效控制：通过最大时间差阈值与会话TTL控制生命周期

章节来源
- [src\main\java\com\keyagree\model\Session.java:48-55](file://src\main\java\com\keyagree\model\Session.java#L48-L55)
- [src\main\java\com\keyagree\service\SessionService.java:21-37](file://src\main\java\com\keyagree\service\SessionService.java#L21-L37)
- [src\main\java\com\keyagree\config\CryptoConfig.java:12-30](file://src\main\java\com\keyagree\config\CryptoConfig.java#L12-L30)
- [test-api.http:10-107](file://test-api.http#L10-L107)

## 依赖关系分析
- 控制器依赖服务与配置：响应方控制器依赖密码学服务、证书服务、会话服务与密码学配置
- 会话服务依赖Redis：用于会话持久化、防重放集合与TTL控制
- 密码学服务依赖BC提供者与HKDF工具：实现签名、哈希、HMAC、AES-GCM与HKDF密钥派生
- DTO与模型：严格的数据契约确保跨节点一致性

```mermaid
classDiagram
class ResponderController {
+respondToKeyAgreement(request)
+verifyAndRespondKeyConfirmation(request)
}
class SessionService {
+saveSession(session)
+getSession(sessionId)
+isSessionIdUsed(sessionId)
+validateTimestamp(timestamp)
+validateAndGetSession(sessionId)
}
class CryptoService {
+generateNonce()
+hashPayload(data)
+sign(data, privateKey)
+verifySignature(data, signature, publicKey)
+deriveSessionKeys(nonceA, nonceB, sessionId)
+calculateHmac(key, data)
+verifyHmac(key, data, expected)
}
class HKDFUtil {
+deriveKeySet(salt, ikm, info)
}
class Session {
+sessionId
+nonceA
+nonceB
+timestampA
+timestampB
+encryptionKey
+macKey
+iv
+status
+sequenceNumber
+createdAt
+expiresAt
}
ResponderController --> SessionService : "使用"
ResponderController --> CryptoService : "使用"
SessionService --> Session : "读写"
CryptoService --> HKDFUtil : "调用"
```

图表来源
- [src\main\java\com\keyagree\controller\ResponderController.java:24-27](file://src\main\java\com\keyagree\controller\ResponderController.java#L24-L27)
- [src\main\java\com\keyagree\service\SessionService.java:18-19](file://src\main\java\com\keyagree\service\SessionService.java#L18-L19)
- [src\main\java\com\keyagree\service\CryptoService.java:23-23](file://src\main\java\com\keyagree\service\CryptoService.java#L23-L23)
- [src\main\java\com\keyagree\util\HKDFUtil.java:36-45](file://src\main\java\com\keyagree\util\HKDFUtil.java#L36-L45)
- [src\main\java\com\keyagree\model\Session.java:12-46](file://src\main\java\com\keyagree\model\Session.java#L12-L46)

章节来源
- [src\main\java\com\keyagree\controller\ResponderController.java:24-27](file://src\main\java\com\keyagree\controller\ResponderController.java#L24-L27)
- [src\main\java\com\keyagree\service\SessionService.java:18-19](file://src\main\java\com\keyagree\service\SessionService.java#L18-L19)
- [src\main\java\com\keyagree\service\CryptoService.java:23-23](file://src\main\java\com\keyagree\service\CryptoService.java#L23-L23)
- [src\main\java\com\keyagree\util\HKDFUtil.java:36-45](file://src\main\java\com\keyagree\util\HKDFUtil.java#L36-L45)
- [src\main\java\com\keyagree\model\Session.java:12-46](file://src\main\java\com\keyagree\model\Session.java#L12-L46)

## 性能考虑
- 密钥派生：HKDF与哈希/签名操作在步骤2同步执行，避免额外往返，提升吞吐
- Redis访问：会话存取与防重放集合操作均为O(1)，注意合理设置TTL与过期清理
- 时间戳校验：在内存中进行毫秒级比较，开销极低
- 加解密：AES-GCM在BC提供者下性能稳定，建议批量处理时复用Cipher实例

## 故障排查指南
- 常见错误码
  - CERT_001：证书无效
  - SIG_001：签名验证失败
  - TIME_001：时间戳无效
  - REPLAY_001：检测到重放攻击
  - SESSION_001：会话不存在
  - SESSION_002：会话已过期
  - SESSION_003：会话已关闭
  - NONCE_001：Nonce不匹配
  - KEY_001：密钥派生失败
  - MAC_001：MAC验证失败
  - CRYPTO_001：加密失败
  - CRYPTO_002：解密失败
  - SEQ_001：序列号无效
- 排查步骤
  - 确认证书链与签名算法一致（RSA-SHA256）
  - 检查时间戳与服务器时间差是否超过阈值
  - 核对会话ID是否重复使用
  - 核对Nonce与时间戳在响应载荷中正确传递
  - 检查Redis连通性与TTL设置
  - 关注日志中的具体错误码与堆栈信息

章节来源
- [src\main\java\com\keyagree\exception\KeyAgreementException.java:7-21](file://src\main\java\com\keyagree\exception\KeyAgreementException.java#L7-L21)
- [src\main\java\com\keyagree\service\SessionService.java:94-103](file://src\main\java\com\keyagree\service\SessionService.java#L94-L103)
- [src\main\java\com\keyagree\service\SessionService.java:119-121](file://src\main\java\com\keyagree\service\SessionService.java#L119-L121)

## 结论
响应方API通过严格的证书与签名验证、防重放与时效控制、同步密钥派生与确认机制，确保了密钥协商过程的安全与可靠。结合清晰的DTO契约与会话状态机，实现了与发起方的无缝协作。生产部署时建议关注Redis性能、时间同步与证书轮换策略，并遵循本文的调用示例与故障排查建议。

## 附录

### API调用示例与调试
- 使用测试脚本（test-api.http）可快速验证端到端流程，包括步骤1至步骤4的完整交互
- 示例请求与响应路径（不含具体值）：
  - 步骤2请求：[test-api.http:33-41](file://test-api.http#L33-L41)
  - 步骤2响应：[test-api.http:43-53](file://test-api.http#L43-L53)
  - 步骤4验证请求：[test-api.http:88-95](file://test-api.http#L88-L95)
  - 步骤4验证响应：[test-api.http:100-107](file://test-api.http#L100-L107)

章节来源
- [test-api.http:27-95](file://test-api.http#L27-L95)