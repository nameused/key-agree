package com.keyagree.service;

import com.keyagree.config.CryptoConfig;
import com.keyagree.util.HKDFUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.springframework.stereotype.Service;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.security.*;
import java.util.Base64;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class CryptoService {
    
    private final CryptoConfig cryptoConfig;
    
    private static final String SIGNATURE_ALGORITHM = "SHA256withRSA";
    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final String AES_GCM_ALGORITHM = "AES/GCM/NoPadding";
    private static final int GCM_IV_LENGTH = 12;
    private static final int GCM_TAG_LENGTH = 128;
    
    static {
        if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null) {
            Security.addProvider(new BouncyCastleProvider());
        }
    }
    
    /**
     * 生成随机Nonce
     */
    public byte[] generateNonce() {
        byte[] nonce = new byte[cryptoConfig.getNonceLength()];
        new SecureRandom().nextBytes(nonce);
        return nonce;
    }
    
    /**
     * 生成UUID作为SessionID
     */
    public String generateSessionId() {
        return UUID.randomUUID().toString();
    }
    
    /**
     * 计算Payload的哈希值
     */
    public byte[] hashPayload(String payload) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return digest.digest(payload.getBytes());
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256算法不可用", e);
        }
    }
    
    /**
     * 使用私钥签名
     */
    public byte[] sign(byte[] data, PrivateKey privateKey) {
        try {
            Signature signature = Signature.getInstance(SIGNATURE_ALGORITHM, BouncyCastleProvider.PROVIDER_NAME);
            signature.initSign(privateKey);
            signature.update(data);
            return signature.sign();
        } catch (Exception e) {
            log.error("签名失败", e);
            throw new RuntimeException("签名失败", e);
        }
    }
    
    /**
     * 使用公钥验证签名
     */
    public boolean verifySignature(byte[] data, byte[] signatureBytes, PublicKey publicKey) {
        try {
            Signature signature = Signature.getInstance(SIGNATURE_ALGORITHM, BouncyCastleProvider.PROVIDER_NAME);
            signature.initVerify(publicKey);
            signature.update(data);
            return signature.verify(signatureBytes);
        } catch (Exception e) {
            log.error("签名验证失败", e);
            return false;
        }
    }
    
    /**
     * 派生会话密钥
     */
    public HKDFUtil.KeySet deriveSessionKeys(byte[] nonceA, byte[] nonceB, String sessionId) {
        // IKM = Nonce_A || Nonce_B
        byte[] ikm = new byte[nonceA.length + nonceB.length];
        System.arraycopy(nonceA, 0, ikm, 0, nonceA.length);
        System.arraycopy(nonceB, 0, ikm, nonceA.length, nonceB.length);
        
        // salt = Hash(SessionID_A)
        byte[] salt = hashPayload(sessionId);
        
        // 派生密钥
        return HKDFUtil.deriveKeySet(salt, ikm, cryptoConfig.getHkdfInfo());
    }
    
    /**
     * 计算HMAC
     */
    public byte[] calculateHmac(byte[] key, String data) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM, BouncyCastleProvider.PROVIDER_NAME);
            SecretKeySpec keySpec = new SecretKeySpec(key, HMAC_ALGORITHM);
            mac.init(keySpec);
            return mac.doFinal(data.getBytes());
        } catch (Exception e) {
            log.error("HMAC计算失败", e);
            throw new RuntimeException("HMAC计算失败", e);
        }
    }
    
    /**
     * 验证HMAC
     */
    public boolean verifyHmac(byte[] key, String data, byte[] expectedHmac) {
        byte[] actualHmac = calculateHmac(key, data);
        return MessageDigest.isEqual(actualHmac, expectedHmac);
    }
    
    /**
     * AES-256-GCM加密
     */
    public byte[] encrypt(byte[] plaintext, byte[] key, byte[] iv, byte[] aad) {
        try {
            Cipher cipher = Cipher.getInstance(AES_GCM_ALGORITHM, BouncyCastleProvider.PROVIDER_NAME);
            GCMParameterSpec gcmSpec = new GCMParameterSpec(GCM_TAG_LENGTH, iv);
            SecretKeySpec keySpec = new SecretKeySpec(key, "AES");
            cipher.init(Cipher.ENCRYPT_MODE, keySpec, gcmSpec);
            
            if (aad != null) {
                cipher.updateAAD(aad);
            }
            
            return cipher.doFinal(plaintext);
        } catch (Exception e) {
            log.error("加密失败", e);
            throw new RuntimeException("加密失败", e);
        }
    }
    
    /**
     * AES-256-GCM解密
     */
    public byte[] decrypt(byte[] ciphertext, byte[] key, byte[] iv, byte[] aad) {
        try {
            Cipher cipher = Cipher.getInstance(AES_GCM_ALGORITHM, BouncyCastleProvider.PROVIDER_NAME);
            GCMParameterSpec gcmSpec = new GCMParameterSpec(GCM_TAG_LENGTH, iv);
            SecretKeySpec keySpec = new SecretKeySpec(key, "AES");
            cipher.init(Cipher.DECRYPT_MODE, keySpec, gcmSpec);
            
            if (aad != null) {
                cipher.updateAAD(aad);
            }
            
            return cipher.doFinal(ciphertext);
        } catch (Exception e) {
            log.error("解密失败", e);
            throw new RuntimeException("解密失败", e);
        }
    }
    
    /**
     * Base64编码
     */
    public String encodeBase64(byte[] data) {
        return Base64.getEncoder().encodeToString(data);
    }
    
    /**
     * Base64解码
     */
    public byte[] decodeBase64(String data) {
        return Base64.getDecoder().decode(data);
    }
}
