package org.flowengine.community.config;


import org.flowengine.common.redis.utils.RedisUtils;
import com.google.common.hash.BloomFilter;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Set;

/**
 * 社区模块布隆过滤器配置
 * <p>
 * 高性能规范第四章4.3节要求：
 * - 布隆过滤器：防止缓存穿透
 * - 适用场景：数据不存在的情况远大于存在的情况
 */
@Component
@RequiredArgsConstructor
public class CommunityBloomFilterConfig {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(CommunityBloomFilterConfig.class);

    private final StringRedisTemplate communityStringRedisTemplate;

    /**
     * 问卷布隆过滤器
     * <p>
     * 配置：
     * - 预期插入数量：100000
     * - 误报率：0.01（1%）
     */
    private BloomFilter<String> questionnaireBloomFilter;

    /**
     * 电子书布隆过滤器
     */
    private BloomFilter<String> ebookBloomFilter;

    /**
     * 文章布隆过滤器
     */
    private BloomFilter<String> articleBloomFilter;

    /**
     * 问答布隆过滤器
     */
    private BloomFilter<String> questionBloomFilter;

    @PostConstruct
    public void init() {
        // 初始化布隆过滤器
        questionnaireBloomFilter = BloomFilter.create(
                com.google.common.hash.Funnels.stringFunnel(StandardCharsets.UTF_8),
                100_000,  // 预期插入数量
                0.01      // 误报率 1%
        );

        ebookBloomFilter = BloomFilter.create(
                com.google.common.hash.Funnels.stringFunnel(StandardCharsets.UTF_8),
                50_000,
                0.01
        );

        articleBloomFilter = BloomFilter.create(
                com.google.common.hash.Funnels.stringFunnel(StandardCharsets.UTF_8),
                200_000,
                0.01
        );

        questionBloomFilter = BloomFilter.create(
                com.google.common.hash.Funnels.stringFunnel(StandardCharsets.UTF_8),
                100_000,
                0.01
        );

        // 从Redis恢复已存在的ID
        warmUpBloomFilters();

        log.info("[Community] 布隆过滤器初始化完成");
    }

    /**
     * 预热布隆过滤器（从Redis恢复已存在的数据ID）
     */
    private void warmUpBloomFilters() {
        try {
            // 预热问卷布隆过滤器
            warmUpFilter(questionnaireBloomFilter, "community:questionnaire:*");
            log.info("[Community] 问卷布隆过滤器预热完成");

            // 预热电子书布隆过滤器
            warmUpFilter(ebookBloomFilter, "community:ebook:*");
            log.info("[Community] 电子书布隆过滤器预热完成");

            // 预热文章布隆过滤器
            warmUpFilter(articleBloomFilter, "community:article:*");
            log.info("[Community] 文章布隆过滤器预热完成");

            // 预热问答布隆过滤器
            warmUpFilter(questionBloomFilter, "community:question:*");
            log.info("[Community] 问答布隆过滤器预热完成");
        } catch (Exception e) {
            log.warn("[Community] 布隆过滤器预热失败，使用空过滤器", e);
        }
    }

    /**
     * 预热单个过滤器
     */
    private void warmUpFilter(BloomFilter<String> filter, String pattern) {
        try {
            Set<String> keys = RedisUtils.keys(pattern);
            if (keys != null) {
                for (String key : keys) {
                    // 从key中提取ID
                    String id = key.substring(key.lastIndexOf(":") + 1);
                    filter.put(id);
                }
            }
        } catch (Exception e) {
            log.warn("[Community] 预热过滤器失败 pattern={}", pattern, e);
        }
    }

    /**
     * 检查问卷是否存在
     */
    public boolean questionnaireExists(Long id) {
        if (questionnaireBloomFilter == null || id == null) {
            return true; // 未知时默认放行
        }
        return questionnaireBloomFilter.mightContain(id.toString());
    }

    /**
     * 添加问卷ID到布隆过滤器
     */
    public void addQuestionnaireId(Long id) {
        if (questionnaireBloomFilter != null && id != null) {
            questionnaireBloomFilter.put(id.toString());
        }
    }

    /**
     * 检查电子书是否存在
     */
    public boolean ebookExists(Long id) {
        if (ebookBloomFilter == null || id == null) {
            return true;
        }
        return ebookBloomFilter.mightContain(id.toString());
    }

    /**
     * 添加电子书ID到布隆过滤器
     */
    public void addEbookId(Long id) {
        if (ebookBloomFilter != null && id != null) {
            ebookBloomFilter.put(id.toString());
        }
    }

    /**
     * 检查文章是否存在
     */
    public boolean articleExists(Long id) {
        if (articleBloomFilter == null || id == null) {
            return true;
        }
        return articleBloomFilter.mightContain(id.toString());
    }

    /**
     * 添加文章ID到布隆过滤器
     */
    public void addArticleId(Long id) {
        if (articleBloomFilter != null && id != null) {
            articleBloomFilter.put(id.toString());
        }
    }

    /**
     * 检查问答是否存在
     */
    public boolean questionExists(Long id) {
        if (questionBloomFilter == null || id == null) {
            return true;
        }
        return questionBloomFilter.mightContain(id.toString());
    }

    /**
     * 添加问答ID到布隆过滤器
     */
    public void addQuestionId(Long id) {
        if (questionBloomFilter != null && id != null) {
            questionBloomFilter.put(id.toString());
        }
    }
}
