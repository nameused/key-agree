package com.keyagree.controller;

import com.keyagree.dto.*;
import com.keyagree.exception.KeyAgreementException;
import com.keyagree.model.Session;
import com.keyagree.service.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * 全局密钥协商控制器
 * 提供一键执行完整密钥协商流程的接口
 */
@Slf4j
@RestController
@RequestMapping("/api/key-agreement")
@RequiredArgsConstructor
public class GlobalKeyAgreementController {

    private final InitiatorController initiatorController;
    private final ResponderController responderController;
    private final SessionController sessionController;
    private final SessionService sessionService;
    private final CryptoService cryptoService;

    /**
     * 执行完整的密钥协商流程（步骤1-4）
     * 自动完成密钥协商，返回会话ID和加密密钥信息
     */
    @PostMapping("/execute")
    public ResponseEntity<KeyAgreementResponse> executeKeyAgreement() {
        log.info("开始执行完整密钥协商流程");

        try {
            // ========== 步骤1：发起协商 ==========
            log.info("[步骤1] 发起协商...");
            ResponseEntity<Step1Response> step1Response = initiatorController.initiateKeyAgreement();
            Step1Response step1 = step1Response.getBody();
            if (step1 == null) {
                throw new KeyAgreementException(KeyAgreementException.ErrorCode.KEY_DERIVATION_FAILED, "步骤1返回为空");
            }
            log.info("[步骤1] 完成，sessionId={}", step1.getPayload().getSessionId());

            // ========== 步骤2：响应协商 ==========
            log.info("[步骤2] 响应协商...");
            Step1Request step2Request = new Step1Request();
            step2Request.setCert(step1.getCert());
            Step1Request.Payload step2Payload = new Step1Request.Payload();
            step2Payload.setNonce(step1.getPayload().getNonce());
            step2Payload.setTimestamp(step1.getPayload().getTimestamp());
            step2Payload.setSessionId(step1.getPayload().getSessionId());
            step2Request.setPayload(step2Payload);
            step2Request.setSignature(step1.getSignature());

            ResponseEntity<Step2Response> step2Response = responderController.respondToKeyAgreement(step2Request);
            Step2Response step2 = step2Response.getBody();
            if (step2 == null) {
                throw new KeyAgreementException(KeyAgreementException.ErrorCode.KEY_DERIVATION_FAILED, "步骤2返回为空");
            }
            log.info("[步骤2] 完成");

            // ========== 步骤3：验证响应并派生密钥 ==========
            log.info("[步骤3] 验证响应并派生密钥...");
            Step3Request step3Request = new Step3Request();
            step3Request.setCert(step2.getCert());
            Step3Request.Payload step3Payload = new Step3Request.Payload();
            step3Payload.setNonceA(step2.getPayload().getNonceA());
            step3Payload.setNonceB(step2.getPayload().getNonceB());
            step3Payload.setTimestamp(step2.getPayload().getTimestamp());
            step3Payload.setSessionId(step2.getPayload().getSessionId());
            step3Request.setPayload(step3Payload);
            step3Request.setSignature(step2.getSignature());

            ResponseEntity<Step3Response> step3Response = initiatorController.verifyResponse(step3Request);
            Step3Response step3 = step3Response.getBody();
            if (step3 == null) {
                throw new KeyAgreementException(KeyAgreementException.ErrorCode.KEY_DERIVATION_FAILED, "步骤3返回为空");
            }
            log.info("[步骤3] 完成，状态={}", step3.getStatus());

            // ========== 步骤4：密钥确认 ==========
            log.info("[步骤4] 密钥确认...");
            // 4.1 发送MAC_A
            Step4Request step4RequestA = new Step4Request();
            step4RequestA.setSessionId(step3.getSessionId());
            step4RequestA.setMac(step3.getMacA());
            step4RequestA.setConfirmId("confirm_A");

            ResponseEntity<Step4Response> step4ResponseA = initiatorController.sendKeyConfirmation(step4RequestA);
            log.info("[步骤4] MAC_A已发送");

            // 4.2 响应方验证MAC_A并返回MAC_B
            ResponseEntity<Step4Response> step4ResponseB = responderController.verifyAndRespondKeyConfirmation(step4RequestA);
            Step4Response step4B = step4ResponseB.getBody();
            if (step4B == null || step4B.getMac() == null) {
                throw new KeyAgreementException(KeyAgreementException.ErrorCode.MAC_VERIFICATION_FAILED, "步骤4响应方未返回MAC_B");
            }
            log.info("[步骤4] MAC_B已接收");

            // 4.3 验证MAC_B
            Step4Request step4RequestB = new Step4Request();
            step4RequestB.setSessionId(step3.getSessionId());
            step4RequestB.setMac(step4B.getMac());
            step4RequestB.setConfirmId("confirm_B");

            ResponseEntity<Step4Response> step4VerifyResponse = initiatorController.verifyKeyConfirmation(step4RequestB);
            Step4Response step4Verify = step4VerifyResponse.getBody();
            log.info("[步骤4] 完成，会话已激活");

            // 获取会话信息
            Session session = sessionService.validateAndGetSession(step3.getSessionId());

            // 构造响应
            KeyAgreementResponse response = KeyAgreementResponse.builder()
                .sessionId(step3.getSessionId())
                .status("ACTIVE")
                .message("密钥协商完成，会话已激活")
                .encryptionKey(cryptoService.encodeBase64(session.getEncryptionKey()))
                .macKey(cryptoService.encodeBase64(session.getMacKey()))
                .iv(cryptoService.encodeBase64(session.getIv()))
                .build();

            log.info("密钥协商流程全部完成，sessionId={}", step3.getSessionId());
            return ResponseEntity.ok(response);

        } catch (KeyAgreementException e) {
            throw e;
        } catch (Exception e) {
            log.error("密钥协商流程执行失败", e);
            throw new KeyAgreementException(KeyAgreementException.ErrorCode.KEY_DERIVATION_FAILED, e);
        }
    }

    /**
     * 执行完整流程并测试加密解密（步骤1-6）
     */
    @PostMapping("/execute-with-test")
    public ResponseEntity<KeyAgreementTestResponse> executeWithTest() {
        log.info("开始执行完整密钥协商流程并测试加密解密");

        try {
            // 执行密钥协商
            ResponseEntity<KeyAgreementResponse> agreementResponse = executeKeyAgreement();
            KeyAgreementResponse agreement = agreementResponse.getBody();
            if (agreement == null) {
                throw new KeyAgreementException(KeyAgreementException.ErrorCode.KEY_DERIVATION_FAILED, "密钥协商返回为空");
            }

            String sessionId = agreement.getSessionId();
            String testData = "Hello, Key Agreement!";
            String testDataBase64 = Base64.getEncoder().encodeToString(testData.getBytes(StandardCharsets.UTF_8));

            // ========== 步骤5：测试加密 ==========
            log.info("[步骤5] 测试加密...");
            EncryptRequest encryptRequest = new EncryptRequest();
            encryptRequest.setSessionId(sessionId);
            encryptRequest.setPlaintext(testDataBase64);

            ResponseEntity<EncryptResponse> encryptResponse = sessionController.encrypt(encryptRequest);
            EncryptResponse encrypt = encryptResponse.getBody();
            if (encrypt == null) {
                throw new KeyAgreementException(KeyAgreementException.ErrorCode.ENCRYPTION_FAILED, "加密返回为空");
            }
            log.info("[步骤5] 加密完成，seq={}", encrypt.getSeq());

            // ========== 步骤5：测试解密 ==========
            log.info("[步骤5] 测试解密...");
            DecryptRequest decryptRequest = new DecryptRequest();
            decryptRequest.setSessionId(sessionId);
            decryptRequest.setSeq(encrypt.getSeq());
            decryptRequest.setCiphertext(encrypt.getCiphertext());
            decryptRequest.setTag(encrypt.getTag());

            ResponseEntity<DecryptResponse> decryptResponse = sessionController.decrypt(decryptRequest);
            DecryptResponse decrypt = decryptResponse.getBody();
            if (decrypt == null) {
                throw new KeyAgreementException(KeyAgreementException.ErrorCode.DECRYPTION_FAILED, "解密返回为空");
            }

            String decryptedText = new String(Base64.getDecoder().decode(decrypt.getPlaintext()), StandardCharsets.UTF_8);
            log.info("[步骤5] 解密完成，原文={}", decryptedText);

            // 验证解密结果
            boolean testPassed = testData.equals(decryptedText);

            // ========== 步骤6：结束会话 ==========
            log.info("[步骤6] 结束会话...");
            CloseSessionRequest closeRequest = new CloseSessionRequest();
            closeRequest.setSessionId(sessionId);
            sessionController.closeSession(closeRequest);
            log.info("[步骤6] 会话已关闭");

            // 构造响应
            KeyAgreementTestResponse response = KeyAgreementTestResponse.builder()
                .sessionId(sessionId)
                .status(testPassed ? "SUCCESS" : "FAILED")
                .message(testPassed ? "密钥协商和加密测试全部成功" : "加密解密测试失败")
                .originalText(testData)
                .decryptedText(decryptedText)
                .testPassed(testPassed)
                .encryptionKey(agreement.getEncryptionKey())
                .build();

            return ResponseEntity.ok(response);

        } catch (KeyAgreementException e) {
            throw e;
        } catch (Exception e) {
            log.error("完整流程测试失败", e);
            throw new KeyAgreementException(KeyAgreementException.ErrorCode.KEY_DERIVATION_FAILED, e);
        }
    }
}
