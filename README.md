# 密钥协商协议 (Key Agreement Protocol)

基于 Spring Boot 实现的密钥协商协议，支持安全的密钥交换和加密通信。

## 特性

- **安全的密钥协商**：基于 RSA 签名 + HKDF 密钥派生
- **双向身份认证**：使用 X.509 数字证书验证身份
- **防重放攻击**：基于会话ID和序列号的防重放机制
- **前向安全**：每次协商生成独立的会话密钥
- **AEAD 加密**：使用 AES-256-GCM 进行数据加密
- **Redis 会话存储**：支持分布式部署和会话共享
- **完整的生命周期管理**：会话创建、激活、关闭全流程
- **一键执行**：提供全局接口自动完成所有协商步骤

## 技术栈

- **框架**：Spring Boot 3.x
- **语言**：Java 17
- **构建工具**：Maven
- **密码学库**：BouncyCastle
- **会话存储**：Redis
- **加密算法**：
  - 非对称加密：RSA-2048
  - 对称加密：AES-256-GCM
  - 密钥派生：HKDF-SHA256
  - 消息认证：HMAC-SHA256
  - 数字签名：SHA256withRSA

## 快速开始

### 1. 环境准备

- JDK 17+
- Maven 3.8+
- Redis 6.0+

### 2. 克隆项目

```bash
git clone <repository-url>
cd key-agree
```

### 3. 生成证书

```bash
# Windows
cd src/main/resources/certs
generate-certs.bat

# Linux/Mac
cd src/main/resources/certs
chmod +x generate-certs.sh
./generate-certs.sh
```

默认密钥库密码：`changeit`

### 4. 配置 Redis

修改 `src/main/resources/application.yml`：

```yaml
spring:
  redis:
    host: localhost
    port: 6379
    database: 0
```

### 5. 启动应用

```bash
mvn spring-boot:run
```

应用将启动在 `http://localhost:8080`

### 6. 快速测试（一键执行）

```bash
# 执行完整密钥协商流程（步骤1-4）
curl -X POST http://localhost:8080/api/key-agreement/execute

# 执行完整流程并测试加密解密（步骤1-6）
curl -X POST http://localhost:8080/api/key-agreement/execute-with-test
```

## 密钥协商流程

### 完整流程图

```
┌─────────────┐                              ┌─────────────┐
│   节点1     │                              │   节点2     │
│  (发起方)   │                              │  (响应方)   │
└──────┬──────┘                              └──────┬──────┘
       │                                           │
       │  步骤1: 发起协商                          │
       │  ─────────────────────────────────────>   │
       │  Cert_A, Nonce_A, Timestamp, SessionID   │
       │  Sig_A = Sign(Hash(Payload))             │
       │                                           │
       │  步骤2: 响应协商                          │
       │  <─────────────────────────────────────   │
       │  Cert_B, Nonce_A, Nonce_B, Timestamp     │
       │  Sig_B = Sign(Hash(Payload))             │
       │                                           │
       │  [双方派生会话密钥]                        │
       │  IKM = Nonce_A || Nonce_B               │
       │  salt = Hash(SessionID)                 │
       │  K_enc, K_mac, K_iv = HKDF(salt, IKM)   │
       │                                           │
       │  步骤4: 密钥确认                          │
       │  MAC_A = HMAC(K_mac, "confirm_A")        │
       │  ─────────────────────────────────────>   │
       │                                           │
       │  MAC_B = HMAC(K_mac, "confirm_B")        │
       │  <─────────────────────────────────────   │
       │                                           │
       │  [会话激活，开始安全通信]                   │
       │  步骤5: 加密通信                          │
       │  <────────────────────────────────────>   │
       │  AES-256-GCM(plaintext, K_enc)           │
       │                                           │
       │  步骤6: 会话结束                          │
       │  ─────────────────────────────────────>   │
       │  安全擦除密钥，标记会话失效                 │
```

### 详细步骤说明

#### 步骤1：发起协商 (Initiator)

**目的**：生成新鲜参数，证明身份，启动会话

**API**: `POST /api/initiator/step1`

**操作**：
1. 生成 Nonce_A (32字节随机数)
2. 生成 Timestamp_A (当前时间戳)
3. 生成 SessionID_A (UUID)
4. 构造 Payload = {Nonce_A, Timestamp_A, SessionID_A}
5. 计算 Hash(Payload)
6. 使用私钥签名：Sig_A = Sign(Hash(Payload))
7. 返回 {Cert_A, Payload, Sig_A}

**请求响应**：
```json
// 请求：无（GET请求）

// 响应
{
  "cert": "Base64(证书)",
  "payload": {
    "nonce": "Base64(Nonce_A)",
    "timestamp": 1713081600000,
    "sessionId": "550e8400-e29b-41d4-a716-446655440000"
  },
  "signature": "Base64(签名)"
}
```

#### 步骤2：响应协商 (Responder)

**目的**：验证节点1身份，防重放，生成响应参数

**API**: `POST /api/responder/step2`

**验证**：
1. 验证证书 Cert_A 有效性
2. 验证签名 Sig_A
3. 检查 SessionID_A 是否已使用（防重放）
4. 检查 Timestamp_A 时效性（默认5分钟）

**操作**：
1. 生成 Nonce_B (32字节随机数)
2. 生成 Timestamp_B
3. 构造 Payload = {Nonce_A, Nonce_B, Timestamp_B, SessionID_A}
4. 计算签名 Sig_B
5. 派生会话密钥
6. 返回 {Cert_B, Payload, Sig_B}

**请求响应**：
```json
// 请求
{
  "cert": "Base64(发起方证书)",
  "payload": {
    "nonce": "Base64(Nonce_A)",
    "timestamp": 1713081600000,
    "sessionId": "550e8400-e29b-41d4-a716-446655440000"
  },
  "signature": "Base64(签名)"
}

// 响应
{
  "cert": "Base64(响应方证书)",
  "payload": {
    "nonce_a": "Base64(Nonce_A)",
    "nonce_b": "Base64(Nonce_B)",
    "timestamp": 1713081600100,
    "sessionId": "550e8400-e29b-41d4-a716-446655440000"
  },
  "signature": "Base64(签名)"
}
```

#### 步骤3：验证响应并派生密钥 (Initiator)

**目的**：验证节点2身份，确认参数完整性，计算会话密钥

**API**: `POST /api/initiator/step3`

**验证**：
1. 验证证书 Cert_B 有效性
2. 验证签名 Sig_B
3. 验证 Payload.nonce_a 与本地 Nonce_A 匹配
4. 检查 Timestamp_B 时效性

**密钥派生**：
```
IKM  = Nonce_A || Nonce_B
salt = Hash(SessionID_A)
info = "KeyAgreement-RS-SIG v1"

PRK   = HKDF-Extract(salt, IKM)
K_enc = HKDF-Expand(PRK, "enc", 32)  // AES-256 加密密钥
K_mac = HKDF-Expand(PRK, "mac", 32)  // HMAC-SHA256 MAC密钥
K_iv  = HKDF-Expand(PRK, "iv", 12)   // IV基值
```

#### 步骤4：密钥确认

**目的**：确保双方计算出相同的密钥，防止中间人攻击

**流程**：
1. 节点1 → 节点2: `MAC_A = HMAC(K_mac, "confirm_A")`
2. 节点2 验证 MAC_A，失败则终止
3. 节点2 → 节点1: `MAC_B = HMAC(K_mac, "confirm_B")`
4. 节点1 验证 MAC_B，失败则终止

**API**:
- `POST /api/initiator/step4/confirm` - 发送 MAC_A
- `POST /api/responder/step4/verify` - 验证 MAC_A，返回 MAC_B
- `POST /api/initiator/step4/verify` - 验证 MAC_B

#### 步骤5：安全通信

**目的**：使用协商密钥保护应用数据

**加密模式**：AES-256-GCM (AEAD)

**数据帧结构**：
```json
{
  "session_id": "会话ID",
  "seq": 123456789,
  "ciphertext": "Base64(加密数据)",
  "tag": "Base64(认证标签)"
}
```

**API**:
- `POST /api/session/encrypt` - 加密数据
- `POST /api/session/decrypt` - 解密数据

**防重放机制**：
- 发送方：严格递增序列号
- 接收方：维护滑动窗口，拒绝重复或乱序包

#### 步骤6：会话结束

**目的**：安全清理会话资源

**API**: `POST /api/session/close`

**请求体**：
```json
{
  "sessionId": "uuid"
}
```

**清理动作**：
1. 内存中安全擦除：Nonce_A, Nonce_B, K_enc, K_mac, K_iv
2. 将会话标记为失效（短时保留防延迟包）
3. 释放会话资源

## API 参考

### 发起方接口 (Initiator)

| 方法 | 端点 | 描述 |
|------|------|------|
| POST | `/api/initiator/step1` | 发起密钥协商 |
| POST | `/api/initiator/step3` | 验证响应并派生密钥 |
| POST | `/api/initiator/step4/confirm` | 发送密钥确认 MAC_A |
| POST | `/api/initiator/step4/verify` | 验证响应方 MAC_B |

### 响应方接口 (Responder)

| 方法 | 端点 | 描述 |
|------|------|------|
| POST | `/api/responder/step2` | 响应密钥协商 |
| POST | `/api/responder/step4/verify` | 验证 MAC_A 并响应 MAC_B |

### 会话接口 (Session)

| 方法 | 端点 | 描述 |
|------|------|------|
| POST | `/api/session/encrypt` | 加密数据 |
| POST | `/api/session/decrypt` | 解密数据 |
| POST | `/api/session/close` | 结束会话 |

### 全局接口 (Global)

| 方法 | 端点 | 描述 |
|------|------|------|
| POST | `/api/key-agreement/execute` | 一键执行密钥协商（步骤1-4） |
| POST | `/api/key-agreement/execute-with-test` | 执行完整流程并测试（步骤1-6） |

**全局接口响应示例** (`/api/key-agreement/execute`):
```json
{
  "sessionId": "550e8400-e29b-41d4-a716-446655440000",
  "status": "ACTIVE",
  "message": "密钥协商完成，会话已激活",
  "encryptionKey": "Base64(加密密钥)",
  "macKey": "Base64(MAC密钥)",
  "iv": "Base64(IV)"
}
```

**全局测试接口响应示例** (`/api/key-agreement/execute-with-test`):
```json
{
  "sessionId": "550e8400-e29b-41d4-a716-446655440000",
  "status": "SUCCESS",
  "message": "密钥协商和加密测试全部成功",
  "originalText": "Hello, Key Agreement!",
  "decryptedText": "Hello, Key Agreement!",
  "testPassed": true,
  "encryptionKey": "Base64(加密密钥)"
}
```

## 配置说明

### application.yml

```yaml
server:
  port: 8080

spring:
  redis:
    host: localhost
    port: 6379
    database: 0

key-agreement:
  crypto:
    t-max-seconds: 300          # 时效检查最大时间差（秒）
    nonce-length: 32            # Nonce长度（字节）
    session-ttl-multiplier: 2   # 会话TTL倍数
    hkdf-info: "KeyAgreement-RS-SIG v1"
  
  certificate:
    initiator:
      keystore-path: classpath:certs/initiator.jks
      keystore-password: changeit
      alias: initiator
    responder:
      keystore-path: classpath:certs/responder.jks
      keystore-password: changeit
      alias: responder
    truststore:
      path: classpath:certs/truststore.jks
      password: changeit
```

## 测试

项目包含 `test-api.http` 文件，可使用 VS Code REST Client 或 IntelliJ HTTP Client 进行测试。

### 完整测试流程

1. 启动 Redis 服务
2. 运行证书生成脚本
3. 启动应用：`mvn spring-boot:run`
4. 按顺序执行 test-api.http 中的请求

## 安全注意事项

1. **证书管理**：生产环境使用 CA 签发的证书，妥善保管私钥
2. **密钥库密码**：修改默认密码，使用强密码策略
3. **Redis 安全**：配置 Redis 认证，使用 SSL/TLS 连接
4. **时效配置**：根据网络环境调整 `t-max-seconds`
5. **日志安全**：避免在生产环境日志中输出敏感信息

## 项目结构

```
key-agree/
├── src/main/java/com/keyagree/
│   ├── KeyAgreeApplication.java
│   ├── config/          # 配置类
│   ├── controller/      # API控制器
│   ├── service/         # 业务服务
│   ├── dto/             # 数据传输对象
│   ├── model/           # 数据模型
│   ├── exception/       # 异常处理
│   └── util/            # 工具类
├── src/main/resources/
│   ├── application.yml
│   └── certs/           # 证书目录
└── pom.xml
```

## 许可证

MIT License
