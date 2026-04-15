# 故障排查与FAQ

<cite>
**本文引用的文件**
- [application.yml](file://src/main/resources/application.yml)
- [GlobalExceptionHandler.java](file://src/main/java/com/keyagree/exception/GlobalExceptionHandler.java)
- [KeyAgreementException.java](file://src/main/java/com/keyagree/exception/KeyAgreementException.java)
- [CryptoConfig.java](file://src/main/java/com/keyagree/config/CryptoConfig.java)
- [RedisConfig.java](file://src/main/java/com/keyagree/config/RedisConfig.java)
- [CertificateConfig.java](file://src/main/java/com/keyagree/config/CertificateConfig.java)
- [CryptoService.java](file://src/main/java/com/keyagree/service/CryptoService.java)
- [CertificateService.java](file://src/main/java/com/keyagree/service/CertificateService.java)
- [SessionService.java](file://src/main/java/com/keyagree/service/SessionService.java)
- [Session.java](file://src/main/java/com/keyagree/model/Session.java)
- [InitiatorController.java](file://src/main/java/com/keyagree/controller/InitiatorController.java)
- [ResponderController.java](file://src/main/java/com/keyagree/controller/ResponderController.java)
- [SessionController.java](file://src/main/java/com/keyagree/controller/SessionController.java)
- [HKDFUtil.java](file://src/main/java/com/keyagree/util/HKDFUtil.java)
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
本指南面向运维与开发人员，聚焦于密钥协商系统的运行时故障排查与常见问题解答。内容覆盖Redis连接失败、证书验证错误、密钥协商失败、会话超时、网络与权限问题等场景，提供错误码含义、诊断步骤、日志分析技巧、性能瓶颈定位与内存泄漏排查建议，并给出健康检查与监控告警思路及紧急应急流程。

## 项目结构
系统采用Spring Boot分层架构，主要模块如下：
- 配置层：Redis、证书、密码学参数配置
- 控制器层：对外暴露密钥协商与加解密接口
- 业务层：会话管理、证书与密码学服务
- 工具层：HKDF密钥派生工具
- 异常层：统一异常处理与错误响应

```mermaid
graph TB
subgraph "配置层"
CFG1["CryptoConfig.java"]
CFG2["RedisConfig.java"]
CFG3["CertificateConfig.java"]
APPYML["application.yml"]
end
subgraph "控制器层"
C1["InitiatorController.java"]
C2["ResponderController.java"]
C3["SessionController.java"]
end
subgraph "业务层"
S1["SessionService.java"]
S2["CertificateService.java"]
S3["CryptoService.java"]
end
subgraph "模型与工具"
M1["Session.java"]
U1["HKDFUtil.java"]
end
C1 --> S1
C1 --> S2
C1 --> S3
C2 --> S1
C2 --> S2
C2 --> S3
C3 --> S1
C3 --> S3
S1 --> M1
S3 --> U1
CFG1 --> S1
CFG1 --> S3
CFG2 --> S1
CFG3 --> S2
APPYML --> CFG1
APPYML --> CFG2
APPYML --> CFG3
```

图表来源
- [CryptoConfig.java:1-32](file://src/main/java/com/keyagree/config/CryptoConfig.java#L1-L32)
- [RedisConfig.java:1-31](file://src/main/java/com/keyagree/config/RedisConfig.java#L1-L31)
- [CertificateConfig.java:1-29](file://src/main/java/com/keyagree/config/CertificateConfig.java#L1-L29)
- [application.yml:1-42](file://src/main/resources/application.yml#L1-L42)
- [InitiatorController.java:1-242](file://src/main/java/com/keyagree/controller/InitiatorController.java#L1-L242)
- [ResponderController.java:1-178](file://src/main/java/com/keyagree/controller/ResponderController.java#L1-L178)
- [SessionController.java:1-158](file://src/main/java/com/keyagree/controller/SessionController.java#L1-L158)
- [SessionService.java:1-141](file://src/main/java/com/keyagree/service/SessionService.java#L1-L141)
- [CertificateService.java:1-216](file://src/main/java/com/keyagree/service/CertificateService.java#L1-L216)
- [CryptoService.java:1-190](file://src/main/java/com/keyagree/service/CryptoService.java#L1-L190)
- [Session.java:1-80](file://src/main/java/com/keyagree/model/Session.java#L1-L80)
- [HKDFUtil.java:1-71](file://src/main/java/com/keyagree/util/HKDFUtil.java#L1-L71)

章节来源
- [application.yml:1-42](file://src/main/resources/application.yml#L1-L42)
- [CryptoConfig.java:1-32](file://src/main/java/com/keyagree/config/CryptoConfig.java#L1-L32)
- [RedisConfig.java:1-31](file://src/main/java/com/keyagree/config/RedisConfig.java#L1-L31)
- [CertificateConfig.java:1-29](file://src/main/java/com/keyagree/config/CertificateConfig.java#L1-L29)

## 核心组件
- 错误码与异常：定义了完整的错误码体系，便于快速定位问题类型
- 会话服务：负责会话存取、状态校验、时间戳与时序校验、防重放
- 证书服务：加载与校验证书、提取公钥、验证证书链
- 密码学服务：签名/验签、HMAC、AES-GCM加解密、HKDF密钥派生、Base64编解码
- 控制器：按协议阶段组织请求处理，调用上述服务并返回标准化响应

章节来源
- [KeyAgreementException.java:1-58](file://src/main/java/com/keyagree/exception/KeyAgreementException.java#L1-L58)
- [SessionService.java:1-141](file://src/main/java/com/keyagree/service/SessionService.java#L1-L141)
- [CertificateService.java:1-216](file://src/main/java/com/keyagree/service/CertificateService.java#L1-L216)
- [CryptoService.java:1-190](file://src/main/java/com/keyagree/service/CryptoService.java#L1-L190)
- [InitiatorController.java:1-242](file://src/main/java/com/keyagree/controller/InitiatorController.java#L1-L242)
- [ResponderController.java:1-178](file://src/main/java/com/keyagree/controller/ResponderController.java#L1-L178)
- [SessionController.java:1-158](file://src/main/java/com/keyagree/controller/SessionController.java#L1-L158)

## 架构总览
系统通过REST接口完成密钥协商与安全通信，核心交互流程如下：

```mermaid
sequenceDiagram
participant ClientA as "客户端A"
participant ClientB as "客户端B"
participant CtrlA as "InitiatorController"
participant CtrlB as "ResponderController"
participant Sess as "SessionService"
participant Cert as "CertificateService"
participant Crypto as "CryptoService"
ClientA->>CtrlA : "步骤1 : 发起协商"
CtrlA->>Crypto : "生成Nonce/SessionId"
CtrlA->>Cert : "读取发起方证书"
CtrlA->>Crypto : "对负载做哈希并签名"
CtrlA->>Sess : "保存INITIATED状态会话"
CtrlA-->>ClientA : "返回证书/Nonce/时间戳/签名"
ClientB->>CtrlB : "步骤2 : 响应协商(携带步骤1响应)"
CtrlB->>Cert : "验证证书/签名"
CtrlB->>Sess : "防重放/时效检查"
CtrlB->>Crypto : "派生会话密钥"
CtrlB->>Sess : "保存RESPONDED状态会话"
CtrlB-->>ClientB : "返回证书/NonceB/时间戳/签名"
ClientA->>CtrlA : "步骤3 : 验证响应并派生密钥(携带步骤2响应)"
CtrlA->>Cert : "验证证书/签名"
CtrlA->>Sess : "Nonce绑定/时间戳检查"
CtrlA->>Crypto : "派生会话密钥"
CtrlA->>Sess : "保存KEY_DERIVED状态会话"
CtrlA-->>ClientA : "返回密钥派生结果"
ClientA->>CtrlA : "步骤4 : 发送密钥确认"
CtrlA->>Crypto : "计算HMAC(confirm_A)"
CtrlA-->>ClientA : "返回确认MAC"
ClientB->>CtrlB : "步骤4 : 验证确认并回发"
CtrlB->>Crypto : "验证HMAC(confirm_A)"
CtrlB->>Crypto : "计算HMAC(confirm_B)"
CtrlB->>Sess : "保存CONFIRMED状态会话"
CtrlB-->>ClientB : "返回确认MAC"
ClientA->>CtrlA : "步骤4 : 验证确认"
CtrlA->>Crypto : "验证HMAC(confirm_B)"
CtrlA->>Sess : "保存ACTIVE状态会话"
CtrlA-->>ClientA : "返回会话激活"
ClientA->>CtrlA : "步骤5 : 加密数据"
ClientA->>CtrlB : "步骤5 : 解密数据"
CtrlA->>Crypto : "AES-GCM加密(含AAD)"
CtrlB->>Crypto : "AES-GCM解密(含AAD)"
CtrlA-->>ClientA : "返回密文/标签"
CtrlB-->>ClientB : "返回明文"
```

图表来源
- [InitiatorController.java:1-242](file://src/main/java/com/keyagree/controller/InitiatorController.java#L1-L242)
- [ResponderController.java:1-178](file://src/main/java/com/keyagree/controller/ResponderController.java#L1-L178)
- [SessionController.java:1-158](file://src/main/java/com/keyagree/controller/SessionController.java#L1-L158)
- [SessionService.java:1-141](file://src/main/java/com/keyagree/service/SessionService.java#L1-L141)
- [CertificateService.java:1-216](file://src/main/java/com/keyagree/service/CertificateService.java#L1-L216)
- [CryptoService.java:1-190](file://src/main/java/com/keyagree/service/CryptoService.java#L1-L190)

## 详细组件分析

### 会话模型与状态机
会话对象包含协商各阶段所需的状态与参数，支持安全擦除敏感数据，防止内存残留。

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
+incrementSequenceNumber()
+clearSensitiveData()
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
Session --> SessionStatus : "状态枚举"
```

图表来源
- [Session.java:1-80](file://src/main/java/com/keyagree/model/Session.java#L1-L80)

章节来源
- [Session.java:1-80](file://src/main/java/com/keyagree/model/Session.java#L1-L80)

### 密钥派生与密码学流程
HKDF根据双方Nonce与会话ID派生三类密钥，配合AES-GCM与HMAC实现保密性与完整性。

```mermaid
flowchart TD
Start(["开始"]) --> Concat["拼接Nonce_A与Nonce_B"]
Concat --> Salt["计算盐值salt=Hash(SessionId)"]
Salt --> HKDF["HKDF-Extract+Expand"]
HKDF --> Derive["派生密钥集<br/>K_enc(32B)/K_mac(32B)/K_iv(12B)"]
Derive --> End(["结束"])
```

图表来源
- [CryptoService.java:98-109](file://src/main/java/com/keyagree/service/CryptoService.java#L98-L109)
- [HKDFUtil.java:36-45](file://src/main/java/com/keyagree/util/HKDFUtil.java#L36-L45)

章节来源
- [CryptoService.java:98-109](file://src/main/java/com/keyagree/service/CryptoService.java#L98-L109)
- [HKDFUtil.java:1-71](file://src/main/java/com/keyagree/util/HKDFUtil.java#L1-L71)

### 统一异常处理与错误码
系统通过全局异常处理器将业务异常映射为标准错误响应，便于前端与监控识别。

```mermaid
flowchart TD
Evt(["捕获异常"]) --> KA["KeyAgreementException"]
Evt --> MV["MethodArgumentNotValidException"]
Evt --> GE["其他Exception"]
KA --> Build1["构建错误响应<br/>包含错误码/消息/时间戳"]
MV --> Build2["构建校验错误响应"]
GE --> Build3["构建通用内部错误响应"]
Build1 --> Ret1["返回400/BAD_REQUEST"]
Build2 --> Ret2["返回400/BAD_REQUEST"]
Build3 --> Ret3["返回500/INTERNAL_SERVER_ERROR"]
```

图表来源
- [GlobalExceptionHandler.java:1-65](file://src/main/java/com/keyagree/exception/GlobalExceptionHandler.java#L1-L65)
- [KeyAgreementException.java:1-58](file://src/main/java/com/keyagree/exception/KeyAgreementException.java#L1-L58)

章节来源
- [GlobalExceptionHandler.java:1-65](file://src/main/java/com/keyagree/exception/GlobalExceptionHandler.java#L1-L65)
- [KeyAgreementException.java:1-58](file://src/main/java/com/keyagree/exception/KeyAgreementException.java#L1-L58)

## 依赖分析
- 配置依赖：CryptoConfig、RedisConfig、CertificateConfig从application.yml读取参数
- 控制器依赖：InitiatorController、ResponderController、SessionController分别依赖会话、证书、密码学服务
- 服务依赖：SessionService依赖RedisTemplate；CertificateService依赖证书配置；CryptoService依赖BC Provider与HKDFUtil
- 模型依赖：Session被多处服务读写

```mermaid
graph LR
APPYML["application.yml"] --> CFG1["CryptoConfig"]
APPYML --> CFG2["RedisConfig"]
APPYML --> CFG3["CertificateConfig"]
C1["InitiatorController"] --> S1["SessionService"]
C1 --> S2["CertificateService"]
C1 --> S3["CryptoService"]
C2["ResponderController"] --> S1
C2 --> S2
C2 --> S3
C3["SessionController"] --> S1
C3 --> S3
S1 --> M1["Session"]
S2 --> CFG3
S3 --> U1["HKDFUtil"]
CFG2 --> S1
```

图表来源
- [application.yml:1-42](file://src/main/resources/application.yml#L1-L42)
- [CryptoConfig.java:1-32](file://src/main/java/com/keyagree/config/CryptoConfig.java#L1-L32)
- [RedisConfig.java:1-31](file://src/main/java/com/keyagree/config/RedisConfig.java#L1-L31)
- [CertificateConfig.java:1-29](file://src/main/java/com/keyagree/config/CertificateConfig.java#L1-L29)
- [InitiatorController.java:1-242](file://src/main/java/com/keyagree/controller/InitiatorController.java#L1-L242)
- [ResponderController.java:1-178](file://src/main/java/com/keyagree/controller/ResponderController.java#L1-L178)
- [SessionController.java:1-158](file://src/main/java/com/keyagree/controller/SessionController.java#L1-L158)
- [SessionService.java:1-141](file://src/main/java/com/keyagree/service/SessionService.java#L1-L141)
- [CertificateService.java:1-216](file://src/main/java/com/keyagree/service/CertificateService.java#L1-L216)
- [CryptoService.java:1-190](file://src/main/java/com/keyagree/service/CryptoService.java#L1-L190)
- [HKDFUtil.java:1-71](file://src/main/java/com/keyagree/util/HKDFUtil.java#L1-L71)

章节来源
- [application.yml:1-42](file://src/main/resources/application.yml#L1-L42)
- [CryptoConfig.java:1-32](file://src/main/java/com/keyagree/config/CryptoConfig.java#L1-L32)
- [RedisConfig.java:1-31](file://src/main/java/com/keyagree/config/RedisConfig.java#L1-L31)
- [CertificateConfig.java:1-29](file://src/main/java/com/keyagree/config/CertificateConfig.java#L1-L29)

## 性能考虑
- Redis连接池与超时：默认连接池大小较小，高并发场景需评估连接池上限与超时设置
- 会话TTL与过期：会话生命周期由配置决定，过短影响可用性，过长占用资源
- 密码学操作：签名、HMAC、AES-GCM、HKDF均为CPU密集型，建议关注JVM GC与线程池配置
- 日志级别：生产环境建议调整为INFO以上，避免DEBUG带来的I/O开销

章节来源
- [application.yml:8-18](file://src/main/resources/application.yml#L8-L18)
- [CryptoConfig.java:12-30](file://src/main/java/com/keyagree/config/CryptoConfig.java#L12-L30)
- [CryptoService.java:137-174](file://src/main/java/com/keyagree/service/CryptoService.java#L137-L174)

## 故障排查指南

### 一、Redis连接失败
- 现象特征
  - 会话保存/查询失败，抛出底层连接异常
  - 接口返回500，日志出现连接超时或拒绝
- 诊断步骤
  - 检查Redis主机与端口配置
  - 使用命令行工具验证连通性
  - 查看连接池配置与峰值使用率
  - 观察Redis慢查询日志
- 处理方案
  - 调整连接池最大连接数与空闲阈值
  - 提升连接超时与命令超时
  - 优化键空间设计，减少热点Key
  - 必要时启用哨兵/集群与自动切换

章节来源
- [application.yml:8-18](file://src/main/resources/application.yml#L8-L18)
- [RedisConfig.java:1-31](file://src/main/java/com/keyagree/config/RedisConfig.java#L1-L31)
- [SessionService.java:27-37](file://src/main/java/com/keyagree/service/SessionService.java#L27-L37)

### 二、证书验证错误
- 错误码
  - CERT_001：证书无效
- 现象特征
  - 步骤1/2/3中证书校验失败
  - 返回400并携带错误码
- 诊断步骤
  - 确认证书路径与别名正确
  - 检查证书是否过期或吊销
  - 校验证书链与信任库配置
  - 对比发起方/响应方证书与别名
- 处理方案
  - 重新生成并部署证书
  - 校正证书配置项与密码
  - 验证信任库包含正确的根/中间证书

章节来源
- [KeyAgreementException.java](file://src/main/java/com/keyagree/exception/KeyAgreementException.java#L8)
- [CertificateService.java:165-186](file://src/main/java/com/keyagree/service/CertificateService.java#L165-L186)
- [CertificateConfig.java:1-29](file://src/main/java/com/keyagree/config/CertificateConfig.java#L1-L29)
- [application.yml:26-38](file://src/main/resources/application.yml#L26-L38)

### 三、密钥协商失败
- 错误码
  - KEY_001：密钥派生失败
  - SIG_001：签名验证失败
  - MAC_001：MAC验证失败
- 现象特征
  - 步骤3/4中派生或MAC校验失败
  - 返回400并携带错误码
- 诊断步骤
  - 检查Nonce一致性与时间戳时效
  - 核对双方证书与私钥匹配
  - 验证HKDF输入材料与协议标识
  - 确保会话状态流转正确
- 处理方案
  - 修复证书与密钥配置
  - 修正Nonce传递与时间戳
  - 校验HKDF参数与实现一致性

章节来源
- [KeyAgreementException.java:16-20](file://src/main/java/com/keyagree/exception/KeyAgreementException.java#L16-L20)
- [CryptoService.java:98-109](file://src/main/java/com/keyagree/service/CryptoService.java#L98-L109)
- [InitiatorController.java:138-148](file://src/main/java/com/keyagree/controller/InitiatorController.java#L138-L148)
- [ResponderController.java:98-110](file://src/main/java/com/keyagree/controller/ResponderController.java#L98-L110)

### 四、会话超时/状态异常
- 错误码
  - TIME_001：时间戳无效
  - SESSION_001：会话不存在
  - SESSION_002：会话已过期
  - SESSION_003：会话已关闭
  - SEQ_001：序列号无效
- 现象特征
  - 加解密时报会话状态错误
  - 时间戳校验失败
- 诊断步骤
  - 检查会话TTL与当前时间差
  - 核对序列号递增与防重放集合
  - 确认会话状态未提前关闭
- 处理方案
  - 调整tMaxSeconds与sessionTtlMultiplier
  - 保证请求顺序与序列号单调递增
  - 清理过期会话并重建协商

章节来源
- [KeyAgreementException.java:10-20](file://src/main/java/com/keyagree/exception/KeyAgreementException.java#L10-L20)
- [SessionService.java:94-124](file://src/main/java/com/keyagree/service/SessionService.java#L94-L124)
- [SessionController.java:95-103](file://src/main/java/com/keyagree/controller/SessionController.java#L95-L103)
- [CryptoConfig.java:24-30](file://src/main/java/com/keyagree/config/CryptoConfig.java#L24-L30)

### 五、网络连接问题
- 现象特征
  - 请求超时或连接被拒
  - 控制台出现网络异常栈
- 诊断步骤
  - 使用ping/ telnet/ nmap验证端口连通
  - 检查防火墙与安全组策略
  - 关注NAT/代理与DNS解析
- 处理方案
  - 放通目标端口与协议
  - 配置内网直连或专线
  - 优化超时与重试策略

章节来源
- [application.yml:1-2](file://src/main/resources/application.yml#L1-L2)

### 六、证书配置问题
- 现象特征
  - 证书加载失败或无法读取
  - Base64编码异常
- 诊断步骤
  - 检查classpath路径与文件存在性
  - 校验keystore/truststore密码
  - 验证别名与证书条目
- 处理方案
  - 使用提供的脚本生成证书
  - 重新导入并校验别名与密码

章节来源
- [application.yml:26-38](file://src/main/resources/application.yml#L26-L38)
- [CertificateConfig.java:16-27](file://src/main/java/com/keyagree/config/CertificateConfig.java#L16-L27)
- [CertificateService.java:32-58](file://src/main/java/com/keyagree/service/CertificateService.java#L32-L58)

### 七、权限问题
- 现象特征
  - 证书文件读取失败
  - Redis访问被拒绝
- 诊断步骤
  - 检查进程用户与文件权限
  - 校验Redis ACL/密码配置
- 处理方案
  - 调整文件属主与权限
  - 配置正确ACL与访问策略

章节来源
- [CertificateService.java:63-71](file://src/main/java/com/keyagree/service/CertificateService.java#L63-L71)
- [application.yml:8-18](file://src/main/resources/application.yml#L8-L18)

### 八、日志分析技巧与调试方法
- 关键日志位置
  - 控制器入口与异常栈
  - 会话服务状态变更与校验日志
  - 密码学服务错误日志
- 调试要点
  - 开启DEBUG级别定位细节
  - 结合错误码快速归类问题
  - 记录请求ID与会话ID串联链路
- 性能瓶颈定位
  - 关注加解密耗时与GC停顿
  - 观察Redis命令耗时与队列堆积
- 内存泄漏排查
  - 检查Session对象敏感字段是否清零
  - 关注大对象与临时数组生命周期

章节来源
- [application.yml:39-42](file://src/main/resources/application.yml#L39-L42)
- [Session.java:61-78](file://src/main/java/com/keyagree/model/Session.java#L61-L78)
- [CryptoService.java:137-174](file://src/main/java/com/keyagree/service/CryptoService.java#L137-L174)
- [SessionService.java:94-124](file://src/main/java/com/keyagree/service/SessionService.java#L94-L124)

### 九、健康检查与监控告警
- 健康检查建议
  - HTTP GET /actuator/health
  - Redis可用性探测（PING）
  - 证书有效期与信任链检查
- 监控指标
  - 接口RT/P95/P99
  - Redis连接池使用率与阻塞数
  - 密码学操作耗时分布
  - 错误码计数与趋势
- 告警阈值
  - RT超过SLA
  - Redis连接池空闲不足
  - 证书剩余天数低于阈值
  - 错误码突增

章节来源
- [application.yml:1-2](file://src/main/resources/application.yml#L1-L2)
- [RedisConfig.java:13-29](file://src/main/java/com/keyagree/config/RedisConfig.java#L13-L29)

### 十、紧急应急流程与数据恢复
- 应急流程
  - 快速隔离故障模块（降级/熔断）
  - 切换备用Redis实例
  - 回滚至上一个稳定版本
  - 通知相关方并启动应急预案
- 数据恢复
  - 备份Redis快照与证书
  - 重建会话状态（基于历史日志）
  - 重新签发证书并替换配置

章节来源
- [SessionService.java:76-89](file://src/main/java/com/keyagree/service/SessionService.java#L76-L89)
- [application.yml:26-38](file://src/main/resources/application.yml#L26-L38)

## 结论
本指南提供了从配置、接口、服务到异常处理的全链路故障排查路径。建议在生产环境中结合健康检查与监控告警，建立自动化的巡检与应急机制，确保系统在复杂环境下保持稳定与安全。

## 附录

### A. 错误码对照表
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

章节来源
- [KeyAgreementException.java:7-20](file://src/main/java/com/keyagree/exception/KeyAgreementException.java#L7-L20)

### B. 常见API测试与前置条件
- 前置条件
  - 启动Redis服务
  - 生成证书（脚本位于资源目录）
  - 启动应用
- 测试用例参考
  - 步骤1/2/3/4/5/6的请求与期望响应

章节来源
- [test-api.http:4-7](file://test-api.http#L4-L7)
- [test-api.http:12-138](file://test-api.http#L12-L138)