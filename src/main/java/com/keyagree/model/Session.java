package com.keyagree.model;

import lombok.Data;

import java.io.Serializable;

@Data
public class Session implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    /** 会话ID */
    private String sessionId;
    
    /** 节点A的Nonce */
    private byte[] nonceA;
    
    /** 节点B的Nonce */
    private byte[] nonceB;
    
    /** 节点A的时间戳 */
    private long timestampA;
    
    /** 节点B的时间戳 */
    private long timestampB;
    
    /** 加密密钥 */
    private byte[] encryptionKey;
    
    /** MAC密钥 */
    private byte[] macKey;
    
    /** IV */
    private byte[] iv;
    
    /** 会话状态 */
    private SessionStatus status;
    
    /** 序列号（用于防重放） */
    private long sequenceNumber;
    
    /** 创建时间 */
    private long createdAt;
    
    /** 过期时间 */
    private long expiresAt;
    
    public enum SessionStatus {
        INITIATED,      // 步骤1完成
        RESPONDED,      // 步骤2完成
        KEY_DERIVED,    // 步骤3完成
        CONFIRMED,      // 步骤4完成
        ACTIVE,         // 可以安全通信
        CLOSED          // 会话结束
    }
    
    public void incrementSequenceNumber() {
        this.sequenceNumber++;
    }
    
    public void clearSensitiveData() {
        // 安全擦除敏感数据
        if (nonceA != null) {
            java.util.Arrays.fill(nonceA, (byte) 0);
        }
        if (nonceB != null) {
            java.util.Arrays.fill(nonceB, (byte) 0);
        }
        if (encryptionKey != null) {
            java.util.Arrays.fill(encryptionKey, (byte) 0);
        }
        if (macKey != null) {
            java.util.Arrays.fill(macKey, (byte) 0);
        }
        if (iv != null) {
            java.util.Arrays.fill(iv, (byte) 0);
        }
    }
}
