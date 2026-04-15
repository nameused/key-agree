package com.keyagree.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class DecryptRequest {
    
    /** 会话ID */
    @NotBlank(message = "会话ID不能为空")
    private String sessionId;
    
    /** 序列号 */
    private long seq;
    
    /** 密文（Base64编码） */
    @NotBlank(message = "密文不能为空")
    private String ciphertext;
    
    /** 认证标签（Base64编码） */
    @NotBlank(message = "认证标签不能为空")
    private String tag;
}
