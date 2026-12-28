package org.flowengine.application.im.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.im.domain.model.entity.ImSensitiveWord;
import org.flowengine.im.domain.repository.ImSensitiveWordStorePort;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 20261227-chenweihua：敏感词管理写操作的确定性领域服务，供 Action Mesh 执行器委派。
 *
 * <p>从 {@code ImSensitiveWordManagementService} 拆出实际 DB 写入与词库重载，
 * 避免授权门禁与 Action 执行器形成 Spring 构造器循环；权限与 Policy 判定由上游与网关承担。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImSensitiveWordWriteService {

    private final ImSensitiveWordStorePort sensitiveWordMapper;
    private final ImSensitiveWordService sensitiveWordService;

    /** 仅在 Action Gateway 放行后调用；args 必须包含 operation。 */
    public Map<String, Object> apply(Map<String, Object> args) {
        String operation = args.get("operation") == null ? "" : String.valueOf(args.get("operation"));
        switch (operation) {
            case "add" -> addSensitiveWord(str(args.get("category")), str(args.get("word")),
                    args.get("isRegex") == null ? null : Boolean.valueOf(String.valueOf(args.get("isRegex"))),
                    str(args.get("remark")));
            case "remove" -> removeSensitiveWord(longOf(args.get("id"), "id"));
            case "status" -> updateSensitiveWordStatus(longOf(args.get("id"), "id"),
                    Integer.valueOf(String.valueOf(args.get("status"))));
            case "reload" -> loadSensitiveWordsFromDatabase();
            default -> throw new ServiceException("[IM_SENSITIVE_UNKNOWN_OPERATION] 不支持的敏感词管理操作: " + operation);
        }
        return Map.of("success", true, "operation", operation);
    }

    public void loadSensitiveWordsFromDatabase() {
        List<ImSensitiveWord> words = sensitiveWordMapper.findAll();
        Map<String, List<String>> wordMap = new java.util.HashMap<>();

        for (ImSensitiveWord word : words) {
            String category = word.getCategory();
            String wordText = word.getWord();
            boolean isRegex = word.getIsRegex() != null && word.getIsRegex();

            if (wordText != null && !wordText.isBlank()) {
                String finalWord = isRegex ? "/" + wordText + "/" : wordText;
                wordMap.computeIfAbsent(category, k -> new ArrayList<>()).add(finalWord);
            }
        }

        sensitiveWordService.initSensitiveWords(wordMap);
        log.info("[SensitiveWord] 从数据库加载敏感词库完成，敏感词总数: {}", words.size());
    }

    public void addSensitiveWord(String category, String word, Boolean isRegex, String remark) {
        ImSensitiveWord sensitiveWord = new ImSensitiveWord();
        sensitiveWord.setCategory(category);
        sensitiveWord.setWord(word);
        sensitiveWord.setIsRegex(isRegex);
        sensitiveWord.setStatus(1);
        sensitiveWord.setRemark(remark);
        sensitiveWord.setCreatedBy("system");

        sensitiveWordMapper.insert(sensitiveWord);
        loadSensitiveWordsFromDatabase();
    }

    public void removeSensitiveWord(Long id) {
        sensitiveWordMapper.deleteById(id);
        loadSensitiveWordsFromDatabase();
    }

    public void updateSensitiveWordStatus(Long id, Integer status) {
        ImSensitiveWord sensitiveWord = sensitiveWordMapper.findById(id);
        if (sensitiveWord == null) {
            throw new ServiceException("[IM_SENSITIVE_WORD_NOT_FOUND] 敏感词不存在: id=" + id);
        }
        sensitiveWord.setStatus(status);
        sensitiveWordMapper.updateById(sensitiveWord);
        loadSensitiveWordsFromDatabase();
    }

    public List<ImSensitiveWord> getAllSensitiveWords() {
        return sensitiveWordMapper.findAll();
    }

    private static Long longOf(Object value, String field) {
        if (value == null) {
            throw new ServiceException("[IM_SENSITIVE_INVALID_PARAM] 缺少参数: " + field);
        }
        try {
            return Long.valueOf(String.valueOf(value));
        } catch (NumberFormatException e) {
            throw new ServiceException("[IM_SENSITIVE_INVALID_PARAM] 参数格式错误: " + field);
        }
    }

    private static String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }
}
