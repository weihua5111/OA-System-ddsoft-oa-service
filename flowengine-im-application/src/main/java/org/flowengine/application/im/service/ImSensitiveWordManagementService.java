package org.flowengine.application.im.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.im.domain.model.entity.ImSensitiveWord;
import org.flowengine.im.domain.repository.ImSensitiveWordRepository;
import org.flowengine.im.infrastructure.mapper.ImSensitiveWordMapper;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * IM敏感词管理服务
 *
 * @author FlowEngine
 * @date 2026-09-12
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImSensitiveWordManagementService {

    private final ImSensitiveWordRepository sensitiveWordRepository;
    private final ImSensitiveWordService sensitiveWordService;
    private final ImSensitiveWordMapper sensitiveWordMapper;

    /**
     * 从数据库加载敏感词库
     */
    public void loadSensitiveWordsFromDatabase() {
        try {
            List<ImSensitiveWord> words = sensitiveWordRepository.findAllEnabled();
            java.util.Map<String, List<String>> wordMap = new java.util.HashMap<>();

            for (ImSensitiveWord word : words) {
                String category = word.getCategory();
                String wordText = word.getWord();
                boolean isRegex = word.getIsRegex() != null && word.getIsRegex();

                if (wordText != null && !wordText.isBlank()) {
                    // 如果是正则表达式，加上/
                    String finalWord = isRegex ? "/" + wordText + "/" : wordText;
                    wordMap.computeIfAbsent(category, k -> new java.util.ArrayList<>()).add(finalWord);
                }
            }

            sensitiveWordService.initSensitiveWords(wordMap);
            log.info("[SensitiveWord] 从数据库加载敏感词库完成，敏感词总数: {}", words.size());
        } catch (Exception e) {
            log.error("[SensitiveWord] 从数据库加载敏感词库失败: {}", e.getMessage(), e);
        }
    }

    /**
     * 添加敏感词
     */
    public void addSensitiveWord(String category, String word, Boolean isRegex, String remark) {
        ImSensitiveWord sensitiveWord = new ImSensitiveWord();
        sensitiveWord.setCategory(category);
        sensitiveWord.setWord(word);
        sensitiveWord.setIsRegex(isRegex);
        sensitiveWord.setStatus(1);
        sensitiveWord.setRemark(remark);
        sensitiveWord.setCreatedBy("system");

        sensitiveWordMapper.insert(sensitiveWord);

        // 重新加载敏感词库
        loadSensitiveWordsFromDatabase();
    }

    /**
     * 删除敏感词
     */
    public void removeSensitiveWord(Long id) {
        sensitiveWordMapper.deleteById(id);

        // 重新加载敏感词库
        loadSensitiveWordsFromDatabase();
    }

    /**
     * 启用/禁用敏感词
     */
    public void updateSensitiveWordStatus(Long id, Integer status) {
        ImSensitiveWord sensitiveWord = sensitiveWordMapper.selectById(id);
        if (sensitiveWord != null) {
            sensitiveWord.setStatus(status);
            sensitiveWordMapper.updateById(sensitiveWord);

            // 重新加载敏感词库
            loadSensitiveWordsFromDatabase();
        }
    }

    /**
     * 获取所有敏感词
     */
    public List<ImSensitiveWord> getAllSensitiveWords() {
        return sensitiveWordMapper.selectList(null);
    }
}
