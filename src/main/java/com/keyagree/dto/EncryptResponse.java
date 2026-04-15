package com.keyagree.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class EncryptResponse {
    
    /** 会话ID */
    private String sessionId;
    
    /** 序列号 */
    private long seq;
    
    /** 密文（Base64编码） */
    private String ciphertext;
    
    /** 认证标签（Base64编码） */
    private String tag;
}
