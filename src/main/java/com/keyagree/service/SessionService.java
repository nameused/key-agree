package com.keyagree.service;

import com.keyagree.config.CryptoConfig;
import com.keyagree.exception.KeyAgreementException;
import com.keyagree.model.Session;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class SessionService {
    
    private final RedisTemplate<String, Object> redisTemplate;
    private final CryptoConfig cryptoConfig;
    
    private static final String SESSION_KEY_PREFIX = "keyagree:session:";
    private static final String SESSION_ID_SET_KEY = "keyagree:session_ids";
    
    /**
     * 保存会话
     */
    public void saveSession(Session session) {
        String key = SESSION_KEY_PREFIX + session.getSessionId();
        redisTemplate.opsForValue().set(key, session, 
            cryptoConfig.getSessionTtlMillis(), TimeUnit.MILLISECONDS);
        
        // 将会话ID添加到集合中，用于防重放检查
        redisTemplate.opsForSet().add(SESSION_ID_SET_KEY, session.getSessionId());
        redisTemplate.expire(SESSION_ID_SET_KEY, cryptoConfig.getSessionTtlMillis(), TimeUnit.MILLISECONDS);
        
        log.debug("会话已保存: {}", session.getSessionId());
    }
    
    /**
     * 获取会话
     */
    public Session getSession(String sessionId) {
        String key = SESSION_KEY_PREFIX + sessionId;
        Object obj = redisTemplate.opsForValue().get(key);
        if (obj == null) {
            return null;
        }
        return (Session) obj;
    }
    
    /**
     * 检查会话是否存在
     */
    public boolean sessionExists(String sessionId) {
        Session session = getSession(sessionId);
        return session != null;
    }
    
    /**
     * 检查会话ID是否已使用（防重放）
     */
    public boolean isSessionIdUsed(String sessionId) {
        return Boolean.TRUE.equals(redisTemplate.opsForSet().isMember(SESSION_ID_SET_KEY, sessionId));
    }
    
    /**
     * 更新会话
     */
    public void updateSession(Session session) {
        saveSession(session);
    }
    
    /**
     * 删除会话
     */
    public void deleteSession(String sessionId) {
        String key = SESSION_KEY_PREFIX + sessionId;
        
        // 先获取会话并清理敏感数据
        Session session = getSession(sessionId);
        if (session != null) {
            session.clearSensitiveData();
            session.setStatus(Session.SessionStatus.CLOSED);
            // 短暂保留以处理延迟包
            redisTemplate.opsForValue().set(key, session, 60, TimeUnit.SECONDS);
        }
        
        log.debug("会话已删除: {}", sessionId);
    }
    
    /**
     * 验证时间戳时效性
     */
    public void validateTimestamp(long timestamp) {
        long currentTime = System.currentTimeMillis();
        long timeDiff = Math.abs(currentTime - timestamp);
        
        if (timeDiff > cryptoConfig.getTMaxMillis()) {
            log.warn("时间戳无效，时间差: {}ms, 最大允许: {}ms", timeDiff, cryptoConfig.getTMaxMillis());
            throw new KeyAgreementException(KeyAgreementException.ErrorCode.TIMESTAMP_INVALID,
                "时间戳无效，请求已过期");
        }
    }
    
    /**
     * 检查会话状态
     */
    public Session validateAndGetSession(String sessionId) {
        Session session = getSession(sessionId);
        
        if (session == null) {
            throw new KeyAgreementException(KeyAgreementException.ErrorCode.SESSION_NOT_FOUND);
        }
        
        if (session.getStatus() == Session.SessionStatus.CLOSED) {
            throw new KeyAgreementException(KeyAgreementException.ErrorCode.SESSION_CLOSED);
        }
        
        if (System.currentTimeMillis() > session.getExpiresAt()) {
            throw new KeyAgreementException(KeyAgreementException.ErrorCode.SESSION_EXPIRED);
        }
        
        return session;
    }
    
    /**
     * 验证序列号（防重放）
     */
    public void validateSequenceNumber(Session session, long receivedSeq) {
        if (receivedSeq <= session.getSequenceNumber()) {
            log.warn("序列号无效: received={}, current={}", receivedSeq, session.getSequenceNumber());
            throw new KeyAgreementException(KeyAgreementException.ErrorCode.SEQUENCE_NUMBER_INVALID);
        }
        
        // 更新序列号
        session.setSequenceNumber(receivedSeq);
        updateSession(session);
    }
}

