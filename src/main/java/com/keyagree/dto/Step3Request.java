package com.keyagree.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class Step3Request {
    
    /** 响应方证书（Base64编码） */
    @NotBlank(message = "证书不能为空")
    private String cert;
    
    /** 载荷 */
    private Payload payload;
    
    /** 签名（Base64编码） */
    @NotBlank(message = "签名不能为空")
    private String signature;
    
    @Data
    public static class Payload {
        /** Nonce_A (Base64编码) */
        @NotBlank(message = "Nonce_A不能为空")
        private String nonceA;
        
        /** Nonce_B (Base64编码) */
        @NotBlank(message = "Nonce_B不能为空")
        private String nonceB;
        
        /** Timestamp_B */
        private long timestamp;
        
        /** SessionID_A */
        @NotBlank(message = "会话ID不能为空")
        private String sessionId;
    }
}
