package com.keyagree.util;

import org.bouncycastle.crypto.digests.SHA256Digest;
import org.bouncycastle.crypto.generators.HKDFBytesGenerator;
import org.bouncycastle.crypto.params.HKDFParameters;

public class HKDFUtil {
    
    /**
     * HKDF-Extract + Expand
     * 
     * @param salt 盐值
     * @param ikm 输入密钥材料
     * @param info 上下文信息
     * @param length 输出长度
     * @return 派生密钥
     */
    public static byte[] deriveKey(byte[] salt, byte[] ikm, String info, int length) {
        HKDFParameters params = new HKDFParameters(ikm, salt, info.getBytes());
        HKDFBytesGenerator hkdf = new HKDFBytesGenerator(new SHA256Digest());
        hkdf.init(params);
        
        byte[] result = new byte[length];
        hkdf.generateBytes(result, 0, length);
        return result;
    }
    
    /**
     * 派生多个密钥
     * 
     * @param salt 盐值
     * @param ikm 输入密钥材料 (Nonce_A || Nonce_B)
     * @param info 协议标识
     * @return 密钥数组 [K_enc, K_mac, K_iv]
     */
    public static KeySet deriveKeySet(byte[] salt, byte[] ikm, String info) {
        // PRK = HKDF-Extract(salt, IKM)
        // 然后分别Expand出不同用途的密钥
        
        byte[] kEnc = deriveKey(salt, ikm, info + "-enc", 32);  // AES-256加密密钥
        byte[] kMac = deriveKey(salt, ikm, info + "-mac", 32);  // HMAC-SHA256密钥
        byte[] kIv = deriveKey(salt, ikm, info + "-iv", 12);    // IV/Nonce基值
        
        return new KeySet(kEnc, kMac, kIv);
    }
    
    public static class KeySet {
        private final byte[] encryptionKey;
        private final byte[] macKey;
        private final byte[] iv;
        
        public KeySet(byte[] encryptionKey, byte[] macKey, byte[] iv) {
            this.encryptionKey = encryptionKey;
            this.macKey = macKey;
            this.iv = iv;
        }
        
        public byte[] getEncryptionKey() {
            return encryptionKey;
        }
        
        public byte[] getMacKey() {
            return macKey;
        }
        
        public byte[] getIv() {
            return iv;
        }
    }
}
