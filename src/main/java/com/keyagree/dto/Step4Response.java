package com.keyagree.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class Step4Response {
    
    /** 会话ID */
    private String sessionId;
    
    /** MAC值（Base64编码） */
    private String mac;
    
    /** 确认标识 */
    private String confirmId;
    
    /** 状态 */
    private String status;
    
    /** 消息 */
    private String message;
}
