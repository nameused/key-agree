package com.keyagree.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class Step4Request {
    
    /** 会话ID */
    @NotBlank(message = "会话ID不能为空")
    private String sessionId;
    
    /** MAC值（Base64编码） */
    @NotBlank(message = "MAC值不能为空")
    private String mac;
    
    /** 确认标识 */
    private String confirmId;
}
