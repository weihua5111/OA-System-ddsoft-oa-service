package org.flowengine.application.im.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.regex.Pattern;

/**
 * IM敏感词过滤服务
 * <p>
 * 功能：
 * 1. 可配置的敏感词库
 * 2. 支持关键词匹配和正则表达式
 * 3. 支持敏感词分类
 * 4. 前端+后端双重过滤
 *
 */
@Slf4j
@Service
public class ImSensitiveWordService {

    /**
     * 是否启用敏感词过滤
     */
    @Value("${flowengine.im.sensitive-word.enabled:false}")
    private boolean enabled;

    /**
     * 敏感词替换符
     */
    @Value("${flowengine.im.sensitive-word.replace-char:***}")
    private String replaceChar;

    /**
     * 敏感词库（从配置文件读取）
     */
    private final Map<String, List<String>> sensitiveWords = new ConcurrentHashMap<>();

    /**
     * 20261227-chenweihua：并发 reload 时 patternCache 与 sensitiveWords 必须作为同一版本切换，
     * 否则读取线程会命中半重建词库或陈旧 Pattern；用读写锁保证 reload 写侧互斥、读侧无锁竞争。
     */
    private final Map<String, Pattern> patternCache = new ConcurrentHashMap<>();
    private final ReentrantReadWriteLock wordLock = new ReentrantReadWriteLock();

    /**
     * 预定义的敏感词分类
     */
    private static final String CATEGORY_POLITICAL = "critical";  // 政治
    private static final String CATEGORY_PORN = "porn";        // 色情
    private static final String CATEGORY_VIOLENCE = "violence";  // 暴力
    private static final String CATEGORY_GAMBLING = "gambling";  // 赌博
    private static final String CATEGORY_DRUG = "drug";        // 毒品
    private static final String CATEGORY_CUSTOM = "custom";      // 自定义

    /**
     * 初始化敏感词库
     */
    public void initSensitiveWords(Map<String, List<String>> configWords) {
        wordLock.writeLock().lock();
        try {
            Map<String, List<String>> nextWords = new HashMap<>();
            Map<String, Pattern> nextPatterns = new HashMap<>();
            if (configWords == null || configWords.isEmpty()) {
                log.info("[SensitiveWord] 未配置敏感词库，使用默认空库");
            } else {
                configWords.forEach((category, words) -> {
                    if (words == null) return;
                    nextWords.put(category, words.stream().filter(Objects::nonNull).toList());
                    for (String word : words) {
                        if (word == null || !word.startsWith("/") || !word.endsWith("/")) continue;
                        try {
                            nextPatterns.put(word, Pattern.compile(word.substring(1, word.length() - 1)));
                        } catch (Exception e) {
                            log.warn("[SensitiveWord] 正则表达式编译失败: word={}, error={}", word, e.getMessage());
                        }
                    }
                });
            }
            this.sensitiveWords.clear();
            this.sensitiveWords.putAll(nextWords);
            this.patternCache.clear();
            this.patternCache.putAll(nextPatterns);
            log.info("[SensitiveWord] 敏感词库初始化完成，分类数: {}, 敏感词总数: {}",
                    sensitiveWords.size(),
                    sensitiveWords.values().stream().mapToInt(List::size).sum());
        } finally {
            wordLock.writeLock().unlock();
        }
    }

    /**
     * 检查文本是否包含敏感词
     *
     * @param text 待检查的文本
     * @return 是否包含敏感词
     */
    public boolean containsSensitiveWord(String text) {
        if (!enabled || text == null || text.isBlank()) {
            return false;
        }

        wordLock.readLock().lock();
        try {
            for (Map.Entry<String, List<String>> entry : sensitiveWords.entrySet()) {
                List<String> words = entry.getValue();
                if (words == null || words.isEmpty()) continue;

                for (String word : words) {
                    if (isSensitiveWord(text, word)) {
                        return true;
                    }
                }
            }
            return false;
        } finally {
            wordLock.readLock().unlock();
        }
    }

    /**
     * 过滤敏感词
     *
     * @param text 待过滤的文本
     * @return 过滤后的文本
     */
    public String filterSensitiveWord(String text) {
        if (!enabled || text == null || text.isBlank()) {
            return text;
        }

        wordLock.readLock().lock();
        try {
            // 按长度降序排序，先匹配长的词（避免"测试"和"测试词"的问题）
            List<String> allWords = sensitiveWords.values().stream()
                    .flatMap(List::stream)
                    .sorted((a, b) -> Integer.compare(b.length(), a.length()))
                    .toList();

            String result = text;
            for (String word : allWords) {
                result = replaceSensitiveWord(result, word);
            }
            return result;
        } finally {
            wordLock.readLock().unlock();
        }
    }

    /**
     * 获取文本中的敏感词列表
     *
     * @param text 待检查的文本
     * @return 敏感词列表
     */
    public List<String> getSensitiveWords(String text) {
        List<String> foundWords = new ArrayList<>();

        if (!enabled || text == null || text.isBlank()) {
            return foundWords;
        }

        wordLock.readLock().lock();
        try {
            for (Map.Entry<String, List<String>> entry : sensitiveWords.entrySet()) {
                List<String> words = entry.getValue();
                if (words == null || words.isEmpty()) continue;

                for (String word : words) {
                    if (isSensitiveWord(text, word)) {
                        foundWords.add(word);
                    }
                }
            }
            return foundWords;
        } finally {
            wordLock.readLock().unlock();
        }
    }

    /**
     * 检查单个敏感词
     */
    private boolean isSensitiveWord(String text, String word) {
        if (word.startsWith("/") && word.endsWith("/")) {
            // 正则表达式匹配
            Pattern pattern = patternCache.get(word);
            if (pattern != null) {
                return pattern.matcher(text).find();
            }
        } else {
            // 关键词匹配
            return text.contains(word);
        }
        return false;
    }

    /**
     * 替换单个敏感词
     */
    private String replaceSensitiveWord(String text, String word) {
        if (word.startsWith("/") && word.endsWith("/")) {
            // 正则表达式替换
            Pattern pattern = patternCache.get(word);
            if (pattern != null) {
                return pattern.matcher(text).replaceAll(replaceChar);
            }
        } else {
            // 关键词替换
            return text.replace(word, replaceChar);
        }
        return text;
    }

    /**
     * 添加敏感词
     *
     * @param category 分类
     * @param word 敏感词
     */
    public void addSensitiveWord(String category, String word) {
        if (category == null || category.isBlank() || word == null || word.isBlank()) {
            return;
        }

        wordLock.writeLock().lock();
        try {
            List<String> words = sensitiveWords.computeIfAbsent(category, k -> new CopyOnWriteArrayList<>());
            if (!words.contains(word)) {
                words.add(word);

                // 如果是正则表达式，编译缓存
                if (word.startsWith("/") && word.endsWith("/")) {
                    String regex = word.substring(1, word.length() - 1);
                    try {
                        patternCache.put(word, Pattern.compile(regex));
                    } catch (Exception e) {
                        log.warn("[SensitiveWord] 正则表达式编译失败: word={}, error={}", word, e.getMessage());
                    }
                }

                log.info("[SensitiveWord] 添加敏感词: category={}, word={}", category, word);
            } else {
                log.warn("[SensitiveWord] 敏感词已存在，跳过添加: category={}, word={}", category, word);
            }
        } finally {
            wordLock.writeLock().unlock();
        }
    }

    /**
     * 删除敏感词
     *
     * @param category 分类
     * @param word 敏感词
     */
    public void removeSensitiveWord(String category, String word) {
        wordLock.writeLock().lock();
        try {
            if (category == null || !sensitiveWords.containsKey(category)) {
                return;
            }

            List<String> words = sensitiveWords.get(category);
            if (words != null) {
                words.removeAll(java.util.Collections.singletonList(word));
                patternCache.remove(word);
            }

            log.info("[SensitiveWord] 删除敏感词: category={}, word={}", category, word);
        } finally {
            wordLock.writeLock().unlock();
        }
    }

    /**
     * 获取所有敏感词
     *
     * @return 敏感词映射
     */
    public Map<String, List<String>> getAllSensitiveWords() {
        wordLock.readLock().lock();
        try {
            Map<String, List<String>> snapshot = new HashMap<>();
            sensitiveWords.forEach((k, v) -> snapshot.put(k, List.copyOf(v)));
            return snapshot;
        } finally {
            wordLock.readLock().unlock();
        }
    }

    /**
     * 获取指定分类的敏感词
     *
     * @param category 分类
     * @return 敏感词列表
     */
    public List<String> getSensitiveWordsByCategory(String category) {
        wordLock.readLock().lock();
        try {
            return List.copyOf(sensitiveWords.getOrDefault(category, List.of()));
        } finally {
            wordLock.readLock().unlock();
        }
    }

    /**
     * 清空敏感词库
     */
    public void clearSensitiveWords() {
        wordLock.writeLock().lock();
        try {
            sensitiveWords.clear();
            patternCache.clear();
            log.info("[SensitiveWord] 敏感词库已清空");
        } finally {
            wordLock.writeLock().unlock();
        }
    }

    /**
     * 是否启用敏感词过滤
     */
    public boolean isEnabled() {
        return enabled;
    }

    /**
     * 设置是否启用敏感词过滤
     */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        log.info("[SensitiveWord] 敏感词过滤状态变更: enabled={}", enabled);
    }
}
