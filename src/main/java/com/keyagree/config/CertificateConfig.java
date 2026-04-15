package com.keyagree.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Data
@Configuration
@ConfigurationProperties(prefix = "key-agreement.certificate")
public class CertificateConfig {
    
    private KeystoreConfig initiator;
    private KeystoreConfig responder;
    private TruststoreConfig truststore;
    
    @Data
    public static class KeystoreConfig {
        private String keystorePath;
        private String keystorePassword;
        private String alias;
    }
    
    @Data
    public static class TruststoreConfig {
        private String path;
        private String password;
    }
}
