package com.keyagree.controller;

import com.keyagree.dto.*;
import com.keyagree.exception.KeyAgreementException;
import com.keyagree.model.Session;
import com.keyagree.service.CryptoService;
import com.keyagree.service.SessionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.security.SecureRandom;

@Slf4j
@RestController
@RequestMapping("/api/session")
@RequiredArgsConstructor
public class SessionController {
    
    private final CryptoService cryptoService;
    private final SessionService sessionService;
    
    /**
     * 步骤5：加密数据
     */
    @PostMapping("/encrypt")
    public ResponseEntity<EncryptResponse> encrypt(@Valid @RequestBody EncryptRequest request) {
        log.debug("加密请求: sessionId={}", request.getSessionId());
        
        try {
            Session session = sessionService.validateAndGetSession(request.getSessionId());
            
            if (session.getStatus() != Session.SessionStatus.ACTIVE) {
                throw new KeyAgreementException(KeyAgreementException.ErrorCode.SESSION_NOT_FOUND, "会话未激活");
            }
            
            // 增加序列号
            session.incrementSequenceNumber();
            long seq = session.getSequenceNumber();
            
            // 解码明文
            byte[] plaintext = cryptoService.decodeBase64(request.getPlaintext());
            
            // 生成随机IV
            byte[] iv = new byte[12];
            new SecureRandom().nextBytes(iv);
            
            // 构造AAD (session_id + seq)
            byte[] aad = String.format("%s:%d", request.getSessionId(), seq).getBytes();
            
            // 加密
            byte[] ciphertext = cryptoService.encrypt(plaintext, session.getEncryptionKey(), iv, aad);
            
            // 分离密文和认证标签 (GCM模式下，最后16字节是认证标签)
            int tagLength = 16;
            byte[] encryptedData = new byte[ciphertext.length - tagLength];
            byte[] tag = new byte[tagLength];
            System.arraycopy(ciphertext, 0, encryptedData, 0, encryptedData.length);
            System.arraycopy(ciphertext, encryptedData.length, tag, 0, tagLength);
            
            // 将IV附加到密文前面
            byte[] finalCiphertext = new byte[iv.length + encryptedData.length];
            System.arraycopy(iv, 0, finalCiphertext, 0, iv.length);
            System.arraycopy(encryptedData, 0, finalCiphertext, iv.length, encryptedData.length);
            
            sessionService.updateSession(session);
            
            EncryptResponse response = EncryptResponse.builder()
                .sessionId(request.getSessionId())
                .seq(seq)
                .ciphertext(cryptoService.encodeBase64(finalCiphertext))
                .tag(cryptoService.encodeBase64(tag))
                .build();
            
            return ResponseEntity.ok(response);
            
        } catch (KeyAgreementException e) {
            throw e;
        } catch (Exception e) {
            log.error("加密失败", e);
            throw new KeyAgreementException(KeyAgreementException.ErrorCode.ENCRYPTION_FAILED, e);
        }
    }
    
    /**
     * 步骤5：解密数据
     */
    @PostMapping("/decrypt")
    public ResponseEntity<DecryptResponse> decrypt(@Valid @RequestBody DecryptRequest request) {
        log.debug("解密请求: sessionId={}, seq={}", request.getSessionId(), request.getSeq());
        
        try {
            Session session = sessionService.validateAndGetSession(request.getSessionId());
            
            if (session.getStatus() != Session.SessionStatus.ACTIVE) {
                throw new KeyAgreementException(KeyAgreementException.ErrorCode.SESSION_NOT_FOUND, "会话未激活");
            }
            
            // 验证序列号（防重放）- 解密时检查此序列号是否已被处理过
            // 注意：解密时接收的seq应该等于或大于当前序列号
            if (request.getSeq() < session.getSequenceNumber()) {
                log.warn("解密时序列号无效: received={}, current={}", request.getSeq(), session.getSequenceNumber());
                throw new KeyAgreementException(KeyAgreementException.ErrorCode.SEQUENCE_NUMBER_INVALID);
            }
            // 更新序列号到接收的值
            session.setSequenceNumber(request.getSeq());
            sessionService.updateSession(session);
            
            // 解码密文和标签
            byte[] ciphertextWithIv = cryptoService.decodeBase64(request.getCiphertext());
            byte[] tag = cryptoService.decodeBase64(request.getTag());
            
            // 分离IV和密文
            byte[] iv = new byte[12];
            byte[] encryptedData = new byte[ciphertextWithIv.length - 12];
            System.arraycopy(ciphertextWithIv, 0, iv, 0, 12);
            System.arraycopy(ciphertextWithIv, 12, encryptedData, 0, encryptedData.length);
            
            // 重组密文+标签
            byte[] ciphertext = new byte[encryptedData.length + tag.length];
            System.arraycopy(encryptedData, 0, ciphertext, 0, encryptedData.length);
            System.arraycopy(tag, 0, ciphertext, encryptedData.length, tag.length);
            
            // 构造AAD
            byte[] aad = String.format("%s:%d", request.getSessionId(), request.getSeq()).getBytes();
            
            // 解密
            byte[] plaintext = cryptoService.decrypt(ciphertext, session.getEncryptionKey(), iv, aad);
            
            DecryptResponse response = DecryptResponse.builder()
                .sessionId(request.getSessionId())
                .seq(request.getSeq())
                .plaintext(cryptoService.encodeBase64(plaintext))
                .build();
            
            return ResponseEntity.ok(response);
            
        } catch (KeyAgreementException e) {
            throw e;
        } catch (Exception e) {
            log.error("解密失败", e);
            throw new KeyAgreementException(KeyAgreementException.ErrorCode.DECRYPTION_FAILED, e);
        }
    }
    
    /**
     * 步骤6：结束会话
     */
    @PostMapping("/close")
    public ResponseEntity<String> closeSession(@Valid @RequestBody CloseSessionRequest request) {
        log.info("关闭会话: sessionId={}", request.getSessionId());
        
        try {
            sessionService.deleteSession(request.getSessionId());
            return ResponseEntity.ok("会话已关闭");
        } catch (Exception e) {
            log.error("关闭会话失败", e);
            throw new KeyAgreementException(KeyAgreementException.ErrorCode.SESSION_NOT_FOUND, e);
        }
    }
}
