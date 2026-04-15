package com.keyagree.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class CloseSessionRequest {
    
    /** 会话ID */
    @NotBlank(message = "会话ID不能为空")
    private String sessionId;
}
