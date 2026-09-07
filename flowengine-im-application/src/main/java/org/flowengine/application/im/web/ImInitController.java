package org.flowengine.application.im.web;

// 开发时间：2026-09-07
// 作者：chenweihua
// 安全加固：迁移fastjson v1到fastjson2，修复SEC-C5反序列化漏洞
// 变更内容：import com.alibaba.fastjson.JSONObject; -> import com.alibaba.fastjson2.JSONObject;
// API变化：fastjson2的API与v1基本兼容，主要区别在于autoType默认关闭
import com.alibaba.fastjson2.JSONObject;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.result.R;
import org.flowengine.infrastructure.im.config.ImSecurityUtil;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 20260426-陈伟华-IM初始化Controller
 * <p>
 * IM前端持久化配置接口
 *
 * @author ChenWeihua, FlowEngine
 */
@Slf4j
@Tag(name = "IM持久化配置接口", description = "IM前端localStorage持久化配置")
@Validated
@RestController
@RequestMapping("/admin/mmLayIMData")
public class ImInitController {

    private final ImSecurityUtil securityUtil;

    public ImInitController(ImSecurityUtil securityUtil) {
        this.securityUtil = securityUtil;
    }

    /**
     * 获取IM前端持久化配置
     * 前端 localStorage 持久化开关，可由后端统一控制
     */
    @GetMapping("/persist/config")
    @Operation(summary = "获取持久化配置", description = "获取IM前端localStorage持久化配置")
    public R<JSONObject> getPersistConfig() {
        JSONObject config = new JSONObject();
        config.put("enabled", true);
        config.put("debug", true);
        config.put("maxSessions", 100);
        config.put("storageKey", "flowengine_im_state");
        log.info("[Persist] 前端持久化配置已获取: enabled={}, debug={}", config.getBoolean("enabled"), config.getBoolean("debug"));
        return R.ok(config);
    }

    /**
     * 获取本地存储的会话数据（用于调试）
     * 返回当前用户在 localStorage 中存储的数据摘要
     */
    @GetMapping("/persist/debug")
    @Operation(summary = "持久化调试信息", description = "获取持久化状态调试信息")
    public R<JSONObject> getPersistDebugInfo() {
        JSONObject debug = new JSONObject();
        Long userId = securityUtil.getCurrentUserId();
        debug.put("userId", userId);
        debug.put("timestamp", System.currentTimeMillis());
        debug.put("timestampStr", java.time.LocalDateTime.now().toString());
        debug.put("message", "前端持久化状态请在浏览器控制台查看 [IM-Persist] 日志");
        debug.put("tip", "在浏览器控制台执行 localStorage.getItem('flowengine_im_state') 可查看完整数据");
        return R.ok(debug);
    }
}
