package com.keyagree.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class EncryptRequest {
    
    /** 会话ID */
    @NotBlank(message = "会话ID不能为空")
    private String sessionId;
    
    /** 明文数据（Base64编码） */
    @NotBlank(message = "数据不能为空")
    private String plaintext;
}
