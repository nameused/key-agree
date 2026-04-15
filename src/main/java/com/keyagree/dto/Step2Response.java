package com.keyagree.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class Step2Response {
    
    /** 响应方证书（Base64编码） */
    private String cert;
    
    /** 载荷 */
    private Payload payload;
    
    /** 签名（Base64编码） */
    private String signature;
    
    @Data
    @Builder
    public static class Payload {
        /** Nonce_A (Base64编码) */
        private String nonceA;
        
        /** Nonce_B (Base64编码) */
        private String nonceB;
        
        /** Timestamp_B */
        private long timestamp;
        
        /** SessionID_A */
        private String sessionId;
    }
}
