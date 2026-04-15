package com.keyagree.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.keyagree.config.CryptoConfig;
import com.keyagree.dto.*;
import com.keyagree.exception.KeyAgreementException;
import com.keyagree.model.Session;
import com.keyagree.service.*;
import com.keyagree.util.HKDFUtil;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.PrivateKey;
import java.security.PublicKey;

@Slf4j
@RestController
@RequestMapping("/api/initiator")
@RequiredArgsConstructor
public class InitiatorController {
    
    private final CryptoService cryptoService;
    private final CertificateService certificateService;
    private final SessionService sessionService;
    private final CryptoConfig cryptoConfig;
    private final ObjectMapper objectMapper;
    
    /**
     * 步骤1：发起协商
     * 生成新鲜参数，构造明文，计算签名，发送报文
     */
    @PostMapping("/step1")
    public ResponseEntity<Step1Response> initiateKeyAgreement() {
        log.info("步骤1: 发起密钥协商");
        
        try {
            // 1. 生成参数
            byte[] nonceA = cryptoService.generateNonce();
            long timestampA = System.currentTimeMillis();
            String sessionId = cryptoService.generateSessionId();
            
            // 2. 构造明文
            String payloadJson = String.format(
                "{\"nonce\":\"%s\",\"timestamp\":%d,\"sessionId\":\"%s\"}",
                cryptoService.encodeBase64(nonceA),
                timestampA,
                sessionId
            );
            
            log.debug("步骤1签名 - Payload: {}", payloadJson);
            log.debug("步骤1签名 - Timestamp: {}", timestampA);
            
            // 3. 计算签名
            byte[] payloadHash = cryptoService.hashPayload(payloadJson);
            PrivateKey privateKey = certificateService.getInitiatorPrivateKey();
            byte[] signature = cryptoService.sign(payloadHash, privateKey);
            
            log.debug("步骤1签名 - PayloadHash: {}", cryptoService.encodeBase64(payloadHash));
            log.debug("步骤1签名 - Signature: {}", cryptoService.encodeBase64(signature));
            
            // 4. 创建会话
            Session session = new Session();
            session.setSessionId(sessionId);
            session.setNonceA(nonceA);
            session.setTimestampA(timestampA);
            session.setStatus(Session.SessionStatus.INITIATED);
            session.setCreatedAt(timestampA);
            session.setExpiresAt(timestampA + cryptoConfig.getSessionTtlMillis());
            session.setSequenceNumber(0);
            sessionService.saveSession(session);
            
            // 5. 构造响应
            Step1Response response = Step1Response.builder()
                .cert(certificateService.getInitiatorCertificateBase64())
                .payload(Step1Response.Payload.builder()
                    .nonce(cryptoService.encodeBase64(nonceA))
                    .timestamp(timestampA)
                    .sessionId(sessionId)
                    .build())
                .signature(cryptoService.encodeBase64(signature))
                .build();
            
            log.info("步骤1完成: sessionId={}", sessionId);
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            log.error("步骤1失败", e);
            throw new KeyAgreementException(KeyAgreementException.ErrorCode.KEY_DERIVATION_FAILED, e);
        }
    }
    
    /**
     * 步骤3：验证响应并派生密钥
     * 验证节点2身份，确认参数完整性，计算会话密钥
     */
    @PostMapping("/step3")
    public ResponseEntity<Step3Response> verifyResponse(@Valid @RequestBody Step3Request request) {
        log.info("步骤3: 验证响应并派生密钥");
        
        try {
            String sessionId = request.getPayload().getSessionId();
            Session session = sessionService.validateAndGetSession(sessionId);
            
            // 1. 验证证书
            if (!certificateService.verifyCertificate(request.getCert())) {
                throw new KeyAgreementException(KeyAgreementException.ErrorCode.CERTIFICATE_INVALID);
            }
            
            // 2. 验证签名
            String payloadJson = String.format(
                "{\"nonce_a\":\"%s\",\"nonce_b\":\"%s\",\"timestamp\":%d,\"sessionId\":\"%s\"}",
                request.getPayload().getNonceA(),
                request.getPayload().getNonceB(),
                request.getPayload().getTimestamp(),
                request.getPayload().getSessionId()
            );
            
            byte[] payloadHash = cryptoService.hashPayload(payloadJson);
            byte[] signature = cryptoService.decodeBase64(request.getSignature());
            PublicKey publicKey = certificateService.getPublicKeyFromCertificate(request.getCert());
            
            if (!cryptoService.verifySignature(payloadHash, signature, publicKey)) {
                throw new KeyAgreementException(KeyAgreementException.ErrorCode.SIGNATURE_INVALID);
            }
            
            // 3. 绑定验证 - 验证Nonce_A是否匹配
            byte[] receivedNonceA = cryptoService.decodeBase64(request.getPayload().getNonceA());
            if (!java.util.Arrays.equals(session.getNonceA(), receivedNonceA)) {
                throw new KeyAgreementException(KeyAgreementException.ErrorCode.NONCE_MISMATCH);
            }
            
            // 4. 时效检查
            sessionService.validateTimestamp(request.getPayload().getTimestamp());
            
            // 5. 保存Nonce_B
            byte[] nonceB = cryptoService.decodeBase64(request.getPayload().getNonceB());
            session.setNonceB(nonceB);
            session.setTimestampB(request.getPayload().getTimestamp());
            
            // 6. 密钥派生
            HKDFUtil.KeySet keySet = cryptoService.deriveSessionKeys(
                session.getNonceA(), 
                session.getNonceB(), 
                sessionId
            );
            
            session.setEncryptionKey(keySet.getEncryptionKey());
            session.setMacKey(keySet.getMacKey());
            session.setIv(keySet.getIv());
            session.setStatus(Session.SessionStatus.KEY_DERIVED);
            sessionService.updateSession(session);
            
            // 计算 MAC_A = HMAC(K_mac, "confirm_A")
            byte[] macA = cryptoService.calculateHmac(session.getMacKey(), "confirm_A");
            
            Step3Response response = Step3Response.builder()
                .sessionId(sessionId)
                .status("KEY_DERIVED")
                .message("密钥派生成功")
                .macA(cryptoService.encodeBase64(macA))
                .confirmId("confirm_A")
                .build();
            
            log.info("步骤3完成: sessionId={}", sessionId);
            return ResponseEntity.ok(response);
            
        } catch (KeyAgreementException e) {
            throw e;
        } catch (Exception e) {
            log.error("步骤3失败", e);
            throw new KeyAgreementException(KeyAgreementException.ErrorCode.KEY_DERIVATION_FAILED, e);
        }
    }
    
    /**
     * 步骤4：发送密钥确认MAC
     */
    @PostMapping("/step4/confirm")
    public ResponseEntity<Step4Response> sendKeyConfirmation(@Valid @RequestBody Step4Request request) {
        log.info("步骤4: 发送密钥确认");
        
        try {
            Session session = sessionService.validateAndGetSession(request.getSessionId());
            
            if (session.getStatus() != Session.SessionStatus.KEY_DERIVED && 
                session.getStatus() != Session.SessionStatus.CONFIRMED) {
                throw new KeyAgreementException(KeyAgreementException.ErrorCode.SESSION_NOT_FOUND, "会话状态无效");
            }
            
            // 计算MAC_A = HMAC(K_mac, "confirm_A")
            byte[] macA = cryptoService.calculateHmac(session.getMacKey(), "confirm_A");
            
            Step4Response response = Step4Response.builder()
                .sessionId(request.getSessionId())
                .mac(cryptoService.encodeBase64(macA))
                .confirmId("confirm_A")
                .status("CONFIRM_SENT")
                .message("密钥确认已发送")
                .build();
            
            log.info("步骤4确认发送: sessionId={}", request.getSessionId());
            return ResponseEntity.ok(response);
            
        } catch (KeyAgreementException e) {
            throw e;
        } catch (Exception e) {
            log.error("步骤4失败", e);
            throw new KeyAgreementException(KeyAgreementException.ErrorCode.MAC_VERIFICATION_FAILED, e);
        }
    }
    
    /**
     * 步骤4：验证响应方的MAC确认
     */
    @PostMapping("/step4/verify")
    public ResponseEntity<Step4Response> verifyKeyConfirmation(@Valid @RequestBody Step4Request request) {
        log.info("步骤4: 验证密钥确认");
        
        try {
            Session session = sessionService.validateAndGetSession(request.getSessionId());
            
            // 验证MAC_B = HMAC(K_mac, "confirm_B")
            byte[] receivedMac = cryptoService.decodeBase64(request.getMac());
            boolean valid = cryptoService.verifyHmac(session.getMacKey(), "confirm_B", receivedMac);
            
            if (!valid) {
                throw new KeyAgreementException(KeyAgreementException.ErrorCode.MAC_VERIFICATION_FAILED);
            }
            
            session.setStatus(Session.SessionStatus.ACTIVE);
            sessionService.updateSession(session);
            
            Step4Response response = Step4Response.builder()
                .sessionId(request.getSessionId())
                .status("ACTIVE")
                .message("密钥协商完成，会话已激活")
                .build();
            
            log.info("步骤4验证完成，会话激活: sessionId={}", request.getSessionId());
            return ResponseEntity.ok(response);
            
        } catch (KeyAgreementException e) {
            throw e;
        } catch (Exception e) {
            log.error("步骤4验证失败", e);
            throw new KeyAgreementException(KeyAgreementException.ErrorCode.MAC_VERIFICATION_FAILED, e);
        }
    }
}
