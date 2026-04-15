package com.keyagree.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Data
@Configuration
@ConfigurationProperties(prefix = "key-agreement.crypto")
public class CryptoConfig {
    
    /** 时效检查最大时间差（秒） */
    private int tMaxSeconds = 300;
    
    /** Nonce长度（字节） */
    private int nonceLength = 32;
    
    /** 会话TTL倍数 */
    private int sessionTtlMultiplier = 2;
    
    /** HKDF协议标识 */
    private String hkdfInfo = "KeyAgreement-RS-SIG v1";
    
    public long getTMaxMillis() {
        return tMaxSeconds * 1000L;
    }
    
    public long getSessionTtlMillis() {
        return getTMaxMillis() * sessionTtlMultiplier;
    }
}
