package org.flowengine.application.im.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import lombok.RequiredArgsConstructor;
import org.flowengine.im.domain.model.aggregate.ImAutoReplySetting;
import org.flowengine.im.domain.model.value.ReplyMatchMode;
import org.flowengine.im.domain.repository.ImAutoReplyRepository;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * IM 自动回复应用服务
 * 支持关键字匹配、模糊匹配、精确匹配
 *
 * JDK 25 + Lombok proc=full 兼容：手动声明 Logger
 */
@Service
@RequiredArgsConstructor
public class ImAutoReplyApplicationService {

    private static final Logger log = LoggerFactory.getLogger(ImAutoReplyApplicationService.class);

    private final ImAutoReplyRepository replyRepository;

    /** 本地缓存（避免频繁查库）：keyword -> replyContent */
    private final Map<String, List<ReplyRule>> localCache = new ConcurrentHashMap<>();

    /**
     * 根据用户消息匹配自动回复
     */
    public String matchReply(String userId, String question) {
        if (question == null || question.isBlank()) {
            return null;
        }
        String normalized = question.trim().toLowerCase();

        List<ReplyRule> rules = loadRules(userId);
        for (ReplyRule rule : rules) {
            if (matches(rule, normalized, question)) {
                log.info("自动回复命中: userId={}, keyword={}, reply={}",
                    userId, rule.keyword, rule.replyContent);
                return rule.replyContent;
            }
        }
        return null;
    }

    private boolean matches(ReplyRule rule, String normalized, String original) {
        if (rule.matchMode == ReplyMatchMode.EXACT) {
            return original.equalsIgnoreCase(rule.keyword);
        }
        return normalized.contains(rule.keyword.toLowerCase());
    }

    private List<ReplyRule> loadRules(String userId) {
        List<ReplyRule> cached = localCache.get(userId);
        if (cached != null) {
            return cached;
        }

        // 20261212 R6-7：Mapper 直连改注入 domain 端口，查询口径（createBy + isOpen=1 +
        // priority 升序、不过滤 del_flag）原样平移至 ImAutoReplyRepositoryImpl，零改动。
        List<ImAutoReplySetting> settings = replyRepository.findOpenByCreatorOrderByPriorityAsc(userId);

        List<ReplyRule> rules = new ArrayList<>();
        for (ImAutoReplySetting setting : settings) {
            if (setting.getKeyword() != null && !setting.getKeyword().isBlank()) {
                rules.add(new ReplyRule(
                    setting.getKeyword(),
                    setting.getReplyContent(),
                    ReplyMatchMode.fromCode(setting.getMatchMode())
                ));
            }
        }

        localCache.put(userId, rules);
        return rules;
    }

    /**
     * 清除用户缓存
     */
    public void evictCache(String userId) {
        localCache.remove(userId);
        log.debug("自动回复缓存已清除: userId={}", userId);
    }

    private record ReplyRule(String keyword, String replyContent, ReplyMatchMode matchMode) {}
}
