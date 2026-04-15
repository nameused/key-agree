package com.keyagree.controller;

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
@RequestMapping("/api/responder")
@RequiredArgsConstructor
public class ResponderController {
    
    private final CryptoService cryptoService;
    private final CertificateService certificateService;
    private final SessionService sessionService;
    private final CryptoConfig cryptoConfig;
    
    /**
     * 步骤2：响应协商
     * 验证节点1身份，生成响应参数
     */
    @PostMapping("/step2")
    public ResponseEntity<Step2Response> respondToKeyAgreement(@Valid @RequestBody Step1Request request) {
        log.info("步骤2: 响应密钥协商");
        
        try {
            // 1. 验证证书
            if (!certificateService.verifyCertificate(request.getCert())) {
                throw new KeyAgreementException(KeyAgreementException.ErrorCode.CERTIFICATE_INVALID);
            }
            
            // 2. 验证签名
            String payloadJson = String.format(
                "{\"nonce\":\"%s\",\"timestamp\":%d,\"sessionId\":\"%s\"}",
                request.getPayload().getNonce(),
                request.getPayload().getTimestamp(),
                request.getPayload().getSessionId()
            );
            
            log.debug("验证签名 - 构造的Payload: {}", payloadJson);
            log.debug("验证签名 - 请求中的Nonce: {}", request.getPayload().getNonce());
            log.debug("验证签名 - 请求中的Timestamp: {}", request.getPayload().getTimestamp());
            log.debug("验证签名 - 请求中的SessionId: {}", request.getPayload().getSessionId());
            
            byte[] payloadHash = cryptoService.hashPayload(payloadJson);
            byte[] signature = cryptoService.decodeBase64(request.getSignature());
            PublicKey publicKey = certificateService.getPublicKeyFromCertificate(request.getCert());
            
            log.debug("验证签名 - PayloadHash: {}", cryptoService.encodeBase64(payloadHash));
            log.debug("验证签名 - Signature: {}", request.getSignature());
            
            if (!cryptoService.verifySignature(payloadHash, signature, publicKey)) {
                log.error("签名验证失败 - 构造的Payload与签名时不一致");
                throw new KeyAgreementException(KeyAgreementException.ErrorCode.SIGNATURE_INVALID);
            }
            
            // 3. 防重放检查 - 检查此session是否已被响应方处理过
            String sessionId = request.getPayload().getSessionId();
            Session existingSession = sessionService.getSession(sessionId);
            if (existingSession != null && existingSession.getStatus() != Session.SessionStatus.INITIATED) {
                // 如果session存在且状态不是INITIATED，说明已被处理过
                throw new KeyAgreementException(KeyAgreementException.ErrorCode.REPLAY_ATTACK);
            }
            
            // 4. 时效检查
            sessionService.validateTimestamp(request.getPayload().getTimestamp());
            
            // 5. 创建或更新会话记录
            Session session;
            if (existingSession != null) {
                // 复用已有的session（同一服务器场景）
                session = existingSession;
            } else {
                // 创建新session（分布式场景，响应方首次见到此session）
                session = new Session();
                session.setSessionId(sessionId);
                session.setNonceA(cryptoService.decodeBase64(request.getPayload().getNonce()));
                session.setTimestampA(request.getPayload().getTimestamp());
                session.setCreatedAt(System.currentTimeMillis());
                session.setExpiresAt(System.currentTimeMillis() + cryptoConfig.getSessionTtlMillis());
                session.setSequenceNumber(0);
            }
            
            // 6. 生成响应参数
            byte[] nonceB = cryptoService.generateNonce();
            long timestampB = System.currentTimeMillis();
            
            // 7. 构造明文
            String responsePayloadJson = String.format(
                "{\"nonce_a\":\"%s\",\"nonce_b\":\"%s\",\"timestamp\":%d,\"sessionId\":\"%s\"}",
                request.getPayload().getNonce(),
                cryptoService.encodeBase64(nonceB),
                timestampB,
                sessionId
            );
            
            // 8. 计算签名
            byte[] responsePayloadHash = cryptoService.hashPayload(responsePayloadJson);
            PrivateKey privateKey = certificateService.getResponderPrivateKey();
            byte[] responseSignature = cryptoService.sign(responsePayloadHash, privateKey);
            
            // 9. 派生会话密钥（节点2在发送响应后可同步执行）
            HKDFUtil.KeySet keySet = cryptoService.deriveSessionKeys(
                session.getNonceA(),
                nonceB,
                sessionId
            );
            
            session.setNonceB(nonceB);
            session.setTimestampB(timestampB);
            session.setEncryptionKey(keySet.getEncryptionKey());
            session.setMacKey(keySet.getMacKey());
            session.setIv(keySet.getIv());
            session.setStatus(Session.SessionStatus.RESPONDED);
            sessionService.updateSession(session);
            
            // 10. 构造响应
            Step2Response response = Step2Response.builder()
                .cert(certificateService.getResponderCertificateBase64())
                .payload(Step2Response.Payload.builder()
                    .nonceA(request.getPayload().getNonce())
                    .nonceB(cryptoService.encodeBase64(nonceB))
                    .timestamp(timestampB)
                    .sessionId(sessionId)
                    .build())
                .signature(cryptoService.encodeBase64(responseSignature))
                .build();
            
            log.info("步骤2完成: sessionId={}", sessionId);
            return ResponseEntity.ok(response);
            
        } catch (KeyAgreementException e) {
            throw e;
        } catch (Exception e) {
            log.error("步骤2失败", e);
            throw new KeyAgreementException(KeyAgreementException.ErrorCode.KEY_DERIVATION_FAILED, e);
        }
    }
    
    /**
     * 步骤4：验证发起方的MAC确认并响应
     */
    @PostMapping("/step4/verify")
    public ResponseEntity<Step4Response> verifyAndRespondKeyConfirmation(@Valid @RequestBody Step4Request request) {
        log.info("步骤4: 验证密钥确认并响应");
        
        try {
            Session session = sessionService.validateAndGetSession(request.getSessionId());
            
            // 验证MAC_A = HMAC(K_mac, "confirm_A")
            byte[] receivedMac = cryptoService.decodeBase64(request.getMac());
            boolean valid = cryptoService.verifyHmac(session.getMacKey(), "confirm_A", receivedMac);
            
            if (!valid) {
                throw new KeyAgreementException(KeyAgreementException.ErrorCode.MAC_VERIFICATION_FAILED);
            }
            
            // 计算MAC_B = HMAC(K_mac, "confirm_B")
            byte[] macB = cryptoService.calculateHmac(session.getMacKey(), "confirm_B");
            
            session.setStatus(Session.SessionStatus.CONFIRMED);
            sessionService.updateSession(session);
            
            Step4Response response = Step4Response.builder()
                .sessionId(request.getSessionId())
                .mac(cryptoService.encodeBase64(macB))
                .confirmId("confirm_B")
                .status("CONFIRMED")
                .message("密钥确认成功")
                .build();
            
            log.info("步骤4响应完成: sessionId={}", request.getSessionId());
            return ResponseEntity.ok(response);
            
        } catch (KeyAgreementException e) {
            throw e;
        } catch (Exception e) {
            log.error("步骤4失败", e);
            throw new KeyAgreementException(KeyAgreementException.ErrorCode.MAC_VERIFICATION_FAILED, e);
        }
    }
}
