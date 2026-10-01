package org.flowengine.application.im.web;

import cn.dev33.satoken.annotation.SaCheckLogin;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.service.ImSensitiveWordManagementService;
import org.flowengine.application.im.service.ImSensitiveWordService;
import org.flowengine.im.domain.model.entity.ImSensitiveWord;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * IM敏感词管理Controller
 *
 * @author FlowEngine
 * @date 2026-09-12
 */
@Slf4j
@SaCheckLogin
@RestController
@RequestMapping("/fe/im/sensitive-word")
@RequiredArgsConstructor
public class ImSensitiveWordController {

    private final ImSensitiveWordService sensitiveWordService;
    private final ImSensitiveWordManagementService managementService;

    /**
     * 获取敏感词配置
     */
    @GetMapping("/config")
    public Map<String, Object> getConfig() {
        Map<String, Object> config = new HashMap<>();
        config.put("enabled", sensitiveWordService.isEnabled());
        config.put("replaceChar", "***");
        // 扁平化敏感词列表（前端期望的是string[]）
        config.put("words", sensitiveWordService.getAllSensitiveWords().values()
                .stream()
                .flatMap(List::stream)
                .toList());
        return config;
    }

    /**
     * 获取所有敏感词
     */
    @GetMapping("/list")
    public List<ImSensitiveWord> getAllSensitiveWords() {
        return managementService.getAllSensitiveWords();
    }

    /**
     * 添加敏感词
     */
    @PostMapping("/add")
    public void addSensitiveWord(
            @RequestParam String category,
            @RequestParam String word,
            @RequestParam(required = false, defaultValue = "false") Boolean isRegex,
            @RequestParam(required = false) String remark
    ) {
        managementService.addSensitiveWord(category, word, isRegex, remark);
    }

    /**
     * 删除敏感词
     */
    @DeleteMapping("/remove")
    public void removeSensitiveWord(@RequestParam Long id) {
        managementService.removeSensitiveWord(id);
    }

    /**
     * 启用/禁用敏感词
     */
    @PutMapping("/status")
    public void updateSensitiveWordStatus(
            @RequestParam Long id,
            @RequestParam Integer status
    ) {
        managementService.updateSensitiveWordStatus(id, status);
    }

    /**
     * 重新加载敏感词库
     */
    @PostMapping("/reload")
    public void reloadSensitiveWords() {
        managementService.loadSensitiveWordsFromDatabase();
    }
}
