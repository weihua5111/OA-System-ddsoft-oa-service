package org.flowengine.application.im.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import lombok.RequiredArgsConstructor;
import org.flowengine.im.domain.model.value.ReplyMatchMode;
import org.flowengine.im.domain.repository.ImAutoReplyRepository;
import org.flowengine.infrastructure.im.cache.ImCacheService;
import org.flowengine.infrastructure.im.mapper.ImAutoReplySettingMapper;
import org.flowengine.infrastructure.im.po.ImAutoReplySettingPO;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * IM 自动回复应用服务
 * 支持关键字匹配、模糊匹配、精确匹配
 *
 * @author ChenWeihua
 * @note JDK 25 + Lombok proc=full 兼容：手动声明 Logger
 */
@Service
@RequiredArgsConstructor
public class ImAutoReplyApplicationService {

    private static final Logger log = LoggerFactory.getLogger(ImAutoReplyApplicationService.class);

    private final ImAutoReplyRepository replyRepository;
    private final ImAutoReplySettingMapper replySettingMapper;
    private final ImCacheService cacheService;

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

        List<ImAutoReplySettingPO> poList = replySettingMapper.selectList(
            new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<ImAutoReplySettingPO>()
                .eq(ImAutoReplySettingPO::getCreateBy, userId)
                .eq(ImAutoReplySettingPO::getIsOpen, 1)
                .orderByAsc(ImAutoReplySettingPO::getPriority)
        );

        List<ReplyRule> rules = new ArrayList<>();
        for (ImAutoReplySettingPO po : poList) {
            if (po.getKeyword() != null && !po.getKeyword().isBlank()) {
                rules.add(new ReplyRule(
                    po.getKeyword(),
                    po.getReplyContent(),
                    ReplyMatchMode.fromCode(po.getMatchMode())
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
