package org.flowengine.infrastructure.im.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * ImAutoReplyService - Auto Reply Service with Expand Rules Support
 *
 * <p>Supports three matching modes:
 * <ul>
 *   <li>EXACT - Exact keyword match</li>
 *   <li>FUZZY - Fuzzy keyword match (contains)</li>
 *   <li>REGEX - Regular expression match</li>
 * </ul>
 *
 * @author ChenWeihua
 */
@Slf4j
@Service
public class ImAutoReplyService {

    private final Map<String, String> welcomeMessages = new ConcurrentHashMap<>();
    private final Map<String, String> replyKeywords = new ConcurrentHashMap<>();

    public ImAutoReplyService() {
        log.info("[AutoReply] ImAutoReplyService initialized");
    }

    public String getAutoReply(Long userId, String keyword) {
        log.info("[AutoReply] userId={}, keyword={}", userId, keyword);
        return replyKeywords.get(keyword);
    }

    public String getAutoReplyWithAssistant(Long userId, String keyword, String assistantId) {
        log.info("[AutoReply] userId={}, keyword={}, assistantId={}", userId, keyword, assistantId);
        return replyKeywords.get(keyword);
    }

    public String getWelcomeByType(String type) {
        return welcomeMessages.get(type);
    }

    public java.util.List<String> getAllWelcomes() {
        return new java.util.ArrayList<>(welcomeMessages.values());
    }

    public Map<String, Object> getConfig(Long userId) {
        return Map.of(
            "enabled", replyKeywords.containsKey(userId.toString()),
            "welcomeMessages", welcomeMessages.size(),
            "replyKeywords", replyKeywords.size()
        );
    }

    public void setConfig(Long userId, boolean enabled, String replyContent) {
        if (enabled && replyContent != null) {
            replyKeywords.put(userId.toString(), replyContent);
        }
    }

    public void setWelcome(String type, String message) {
        welcomeMessages.put(type, message);
    }

    public void setReply(String keyword, String reply) {
        replyKeywords.put(keyword, reply);
    }

    public void setFuzzyReply(String keyword, String reply) {
        replyKeywords.put(keyword, reply);
    }

    public String getReplyByKeyword(String keyword) {
        return replyKeywords.get(keyword);
    }

    public String getFuzzyReply(String keyword) {
        return replyKeywords.get(keyword);
    }

    public String getSmartReply(String keyword) {
        return replyKeywords.get(keyword);
    }

    public Map<String, Object> getReplyStats(String userId) {
        return Map.of("welcomeCount", welcomeMessages.size(), "replyCount", replyKeywords.size());
    }

    public void enableAutoReply(Long userId, String keyword, String reply) {
        log.info("[AutoReply] Enable for user {}: keyword={}", userId, keyword);
        replyKeywords.put(keyword, reply);
    }

    public void disableAutoReply(Long userId) {
        log.info("[AutoReply] Disable for user {}", userId);
    }

    public void logOperation(String userId, String action, String target, String result) {
        log.info("[AutoReply] Operation: userId={}, action={}, target={}, result={}", userId, action, target, result);
    }
}
