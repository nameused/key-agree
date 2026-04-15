package com.keyagree.exception;

public class KeyAgreementException extends RuntimeException {
    
    private final ErrorCode errorCode;
    
    public enum ErrorCode {
        CERTIFICATE_INVALID("CERT_001", "证书无效"),
        SIGNATURE_INVALID("SIG_001", "签名验证失败"),
        TIMESTAMP_INVALID("TIME_001", "时间戳无效"),
        REPLAY_ATTACK("REPLAY_001", "检测到重放攻击"),
        SESSION_NOT_FOUND("SESSION_001", "会话不存在"),
        SESSION_EXPIRED("SESSION_002", "会话已过期"),
        SESSION_CLOSED("SESSION_003", "会话已关闭"),
        NONCE_MISMATCH("NONCE_001", "Nonce不匹配"),
        KEY_DERIVATION_FAILED("KEY_001", "密钥派生失败"),
        MAC_VERIFICATION_FAILED("MAC_001", "MAC验证失败"),
        ENCRYPTION_FAILED("CRYPTO_001", "加密失败"),
        DECRYPTION_FAILED("CRYPTO_002", "解密失败"),
        SEQUENCE_NUMBER_INVALID("SEQ_001", "序列号无效");
        
        private final String code;
        private final String message;
        
        ErrorCode(String code, String message) {
            this.code = code;
            this.message = message;
        }
        
        public String getCode() {
            return code;
        }
        
        public String getMessage() {
            return message;
        }
    }
    
    public KeyAgreementException(ErrorCode errorCode) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
    }
    
    public KeyAgreementException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }
    
    public KeyAgreementException(ErrorCode errorCode, Throwable cause) {
        super(errorCode.getMessage(), cause);
        this.errorCode = errorCode;
    }
    
    public ErrorCode getErrorCode() {
        return errorCode;
    }
}
