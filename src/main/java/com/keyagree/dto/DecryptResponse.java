package com.keyagree.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class DecryptResponse {
    
    /** 会话ID */
    private String sessionId;
    
    /** 序列号 */
    private long seq;
    
    /** 明文（Base64编码） */
    private String plaintext;
}
