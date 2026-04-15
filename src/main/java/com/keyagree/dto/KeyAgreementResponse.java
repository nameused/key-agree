package com.keyagree.dto;

import lombok.Builder;
import lombok.Data;

/**
 * 密钥协商完整流程响应
 */
@Data
@Builder
public class KeyAgreementResponse {
    
    /** 会话ID */
    private String sessionId;
    
    /** 状态 */
    private String status;
    
    /** 消息 */
    private String message;
    
    /** 加密密钥 (Base64编码) */
    private String encryptionKey;
    
    /** MAC密钥 (Base64编码) */
    private String macKey;
    
    /** IV (Base64编码) */
    private String iv;
}
