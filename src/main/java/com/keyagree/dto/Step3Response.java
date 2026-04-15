package com.keyagree.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class Step3Response {
    
    /** 会话ID */
    private String sessionId;
    
    /** 状态 */
    private String status;
    
    /** 消息 */
    private String message;
    
    /** MAC_A 值 (Base64编码) - 用于步骤4密钥确认 */
    private String macA;
    
    /** 确认标识 */
    private String confirmId;
}
