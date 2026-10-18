package org.flowengine.application.im.web;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckRole;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.service.ImSensitiveWordManagementService;
import org.flowengine.application.im.service.ImSensitiveWordService;
import org.flowengine.common.core.constant.TenantConstants;
import org.flowengine.common.result.R;
import org.flowengine.im.domain.model.entity.ImSensitiveWord;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * IM敏感词管理Controller
 * <p>
 * 20261007：全部端点改走统一 {@link R} 外壳。此前返回裸 Map/List 甚至 void，
 * 前端 axios 包装层取不到 code 字段会判成后端失败并弹「the backend request error」，
 * 而 HTTP 实际是 200、控制台也不报错，问题很难定位。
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
    public R<Map<String, Object>> getConfig() {
        Map<String, Object> config = new HashMap<>();
        config.put("enabled", sensitiveWordService.isEnabled());
        config.put("replaceChar", "***");
        // 扁平化敏感词列表（前端期望的是string[]）
        config.put("words", sensitiveWordService.getAllSensitiveWords().values()
                .stream()
                .flatMap(List::stream)
                .toList());
        return R.ok(config);
    }

    /**
     * 获取所有敏感词
     */
    @GetMapping("/list")
    public R<List<ImSensitiveWord>> getAllSensitiveWords() {
        return R.ok(managementService.getAllSensitiveWords());
    }

    /**
     * 添加敏感词
     * <p>
     * 写操作也回 R.ok：void 返回体是空的，前端拿不到 code 同样会误判失败。
     */
    @SaCheckRole(TenantConstants.SUPER_ADMIN_ROLE_KEY)
    @PostMapping("/add")
    public R<Map<String, Object>> addSensitiveWord(
            @RequestParam String category,
            @RequestParam String word,
            @RequestParam(required = false, defaultValue = "false") Boolean isRegex,
            @RequestParam(required = false) String remark
    ) {
        managementService.addSensitiveWord(category, word, isRegex, remark);
        return R.ok(Map.of("success", true, "category", category, "word", word));
    }

    /**
     * 删除敏感词
     */
    @SaCheckRole(TenantConstants.SUPER_ADMIN_ROLE_KEY)
    @DeleteMapping("/remove")
    public R<Map<String, Object>> removeSensitiveWord(@RequestParam Long id) {
        managementService.removeSensitiveWord(id);
        return R.ok(Map.of("success", true, "id", id));
    }

    /**
     * 启用/禁用敏感词
     */
    @SaCheckRole(TenantConstants.SUPER_ADMIN_ROLE_KEY)
    @PutMapping("/status")
    public R<Map<String, Object>> updateSensitiveWordStatus(
            @RequestParam Long id,
            @RequestParam Integer status
    ) {
        managementService.updateSensitiveWordStatus(id, status);
        return R.ok(Map.of("success", true, "id", id, "status", status));
    }

    /**
     * 重新加载敏感词库
     */
    @SaCheckRole(TenantConstants.SUPER_ADMIN_ROLE_KEY)
    @PostMapping("/reload")
    public R<Map<String, Object>> reloadSensitiveWords() {
        managementService.loadSensitiveWordsFromDatabase();
        return R.ok(Map.of("success", true));
    }
}
