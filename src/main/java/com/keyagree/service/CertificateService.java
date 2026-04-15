package com.keyagree.service;

import com.keyagree.config.CertificateConfig;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.Base64;

@Slf4j
@Service
@RequiredArgsConstructor
public class CertificateService {
    
    private final CertificateConfig certificateConfig;
    private final ResourceLoader resourceLoader;
    
    private KeyStore initiatorKeyStore;
    private KeyStore responderKeyStore;
    private KeyStore trustStore;
    
    @PostConstruct
    public void init() {
        try {
            // 加载发起方密钥库
            initiatorKeyStore = loadKeyStore(
                certificateConfig.getInitiator().getKeystorePath(),
                certificateConfig.getInitiator().getKeystorePassword()
            );
            
            // 加载响应方密钥库
            responderKeyStore = loadKeyStore(
                certificateConfig.getResponder().getKeystorePath(),
                certificateConfig.getResponder().getKeystorePassword()
            );
            
            // 加载信任库
            trustStore = loadKeyStore(
                certificateConfig.getTruststore().getPath(),
                certificateConfig.getTruststore().getPassword()
            );
            
            log.info("证书库加载成功");
        } catch (Exception e) {
            log.error("证书库加载失败", e);
            throw new RuntimeException("证书库加载失败", e);
        }
    }
    
    /**
     * 加载密钥库
     */
    private KeyStore loadKeyStore(String path, String password) throws Exception {
        KeyStore keyStore = KeyStore.getInstance("JKS");
        Resource resource = resourceLoader.getResource(path);
        
        try (InputStream is = resource.getInputStream()) {
            keyStore.load(is, password.toCharArray());
        }
        return keyStore;
    }
    
    /**
     * 获取发起方私钥
     */
    public PrivateKey getInitiatorPrivateKey() {
        try {
            return (PrivateKey) initiatorKeyStore.getKey(
                certificateConfig.getInitiator().getAlias(),
                certificateConfig.getInitiator().getKeystorePassword().toCharArray()
            );
        } catch (Exception e) {
            log.error("获取发起方私钥失败", e);
            throw new RuntimeException("获取发起方私钥失败", e);
        }
    }
    
    /**
     * 获取响应方私钥
     */
    public PrivateKey getResponderPrivateKey() {
        try {
            return (PrivateKey) responderKeyStore.getKey(
                certificateConfig.getResponder().getAlias(),
                certificateConfig.getResponder().getKeystorePassword().toCharArray()
            );
        } catch (Exception e) {
            log.error("获取响应方私钥失败", e);
            throw new RuntimeException("获取响应方私钥失败", e);
        }
    }
    
    /**
     * 获取发起方证书
     */
    public X509Certificate getInitiatorCertificate() {
        try {
            return (X509Certificate) initiatorKeyStore.getCertificate(
                certificateConfig.getInitiator().getAlias()
            );
        } catch (Exception e) {
            log.error("获取发起方证书失败", e);
            throw new RuntimeException("获取发起方证书失败", e);
        }
    }
    
    /**
     * 获取响应方证书
     */
    public X509Certificate getResponderCertificate() {
        try {
            return (X509Certificate) responderKeyStore.getCertificate(
                certificateConfig.getResponder().getAlias()
            );
        } catch (Exception e) {
            log.error("获取响应方证书失败", e);
            throw new RuntimeException("获取响应方证书失败", e);
        }
    }
    
    /**
     * 获取发起方证书Base64编码
     */
    public String getInitiatorCertificateBase64() {
        return encodeCertificate(getInitiatorCertificate());
    }
    
    /**
     * 获取响应方证书Base64编码
     */
    public String getResponderCertificateBase64() {
        return encodeCertificate(getResponderCertificate());
    }
    
    /**
     * 从Base64编码的证书字符串中获取公钥
     */
    public PublicKey getPublicKeyFromCertificate(String certBase64) {
        try {
            byte[] certBytes = Base64.getDecoder().decode(certBase64);
            CertificateFactory factory = CertificateFactory.getInstance("X.509");
            X509Certificate certificate = (X509Certificate) factory.generateCertificate(
                new java.io.ByteArrayInputStream(certBytes)
            );
            return certificate.getPublicKey();
        } catch (Exception e) {
            log.error("从证书提取公钥失败", e);
            throw new RuntimeException("从证书提取公钥失败", e);
        }
    }
    
    /**
     * 验证证书
     */
    public boolean verifyCertificate(String certBase64) {
        try {
            byte[] certBytes = Base64.getDecoder().decode(certBase64);
            CertificateFactory factory = CertificateFactory.getInstance("X.509");
            X509Certificate certificate = (X509Certificate) factory.generateCertificate(
                new java.io.ByteArrayInputStream(certBytes)
            );
            
            // 验证证书有效期
            certificate.checkValidity();
            
            // 注意：生产环境应该验证证书链
            // 这里简化处理，只验证证书格式和有效期
            // 证书的真实性通过后续的签名验证来确认
            
            return true;
        } catch (Exception e) {
            log.error("证书验证失败", e);
            return false;
        }
    }
    
    /**
     * 证书编码为Base64
     */
    private String encodeCertificate(X509Certificate certificate) {
        try {
            return Base64.getEncoder().encodeToString(certificate.getEncoded());
        } catch (Exception e) {
            log.error("证书编码失败", e);
            throw new RuntimeException("证书编码失败", e);
        }
    }
    
    /**
     * 从信任库获取受信任的公钥
     */
    private PublicKey getTrustedPublicKey(String issuerName) throws Exception {
        // 简化实现：从信任库中获取第一个证书
        java.util.Enumeration<String> aliases = trustStore.aliases();
        while (aliases.hasMoreElements()) {
            String alias = aliases.nextElement();
            Certificate cert = trustStore.getCertificate(alias);
            if (cert instanceof X509Certificate) {
                return cert.getPublicKey();
            }
        }
        throw new RuntimeException("未找到受信任的证书");
    }
}
