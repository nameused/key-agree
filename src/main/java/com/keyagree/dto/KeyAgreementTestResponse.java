package com.keyagree.dto;

import lombok.Builder;
import lombok.Data;

/**
 * 密钥协商完整流程（含测试）响应
 */
@Data
@Builder
public class KeyAgreementTestResponse {
    
    /** 会话ID */
    private String sessionId;
    
    /** 状态 */
    private String status;
    
    /** 消息 */
    private String message;
    
    /** 原始测试文本 */
    private String originalText;
    
    /** 解密后的文本 */
    private String decryptedText;
    
    /** 测试是否通过 */
    private boolean testPassed;
    
    /** 加密密钥 (Base64编码) */
    private String encryptionKey;
}
