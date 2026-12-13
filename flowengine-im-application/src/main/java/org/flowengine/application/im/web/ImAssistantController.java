package org.flowengine.application.im.web;

import cn.dev33.satoken.annotation.SaCheckLogin;
// 开发时间：2026-09-07
// 作者：chenweihua
// 安全加固：迁移fastjson v1到fastjson2，修复SEC-C5反序列化漏洞
// 变更内容：import com.alibaba.fastjson.JSONObject; -> import com.alibaba.fastjson2.JSONObject;
// API变化：fastjson2的API与v1基本兼容，主要区别在于autoType默认关闭
import com.alibaba.fastjson2.JSONObject;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.service.ImAssistantApplicationService;
import org.flowengine.common.core.domain.R;
import org.flowengine.im.domain.model.aggregate.ImAssistantSetting;
import org.flowengine.im.domain.repository.ImSecurityPort;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * IM小助手Controller
 * <p>
 * 高性能版小助手接口 (/fe/im/assistant/*)
 * 对齐前端小助手 API：
 * - /fe/im/assistant/list             - 获取小助手列表
 * - /fe/im/assistant/config          - 获取助手配置
 * - /fe/im/assistant/receivers      - 获取接待人列表
 * - /fe/im/assistant/tips           - 获取智能提示词
 * - /fe/im/assistant/reply          - 获取自动回复
 * - /fe/im/assistant/transfer      - 转人工
 * - /fe/im/assistant/endConsult      - 结束咨询
 * - /fe/im/assistant/feedback        - 满意度反馈
 *
 */
@Slf4j
@Tag(name = "IM小助手接口", description = "小助手配置、智能提示、自动回复、转人工")
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/fe/im/assistant")
public class ImAssistantController {

    private final ImAssistantApplicationService assistantService;
    private final ImSecurityPort securityUtil;

    /**
     * 获取小助手列表
     */
    @SaCheckLogin
    @GetMapping("/list")
    @Operation(summary = "获取小助手列表", description = "获取当前用户可用的所有小助手")
    public R<List<Map<String, Object>>> getAssistantList() {
        try {
            var assistants = assistantService.getAllAssistants();
            var result = assistants.stream()
                    .map(assistantService::buildAssistantConfig)
                    .toList();
            return R.ok(result);
        } catch (Exception e) {
            log.error("[Assistant] 获取小助手列表失败: {}", e.getMessage());
            return R.fail("获取小助手列表失败");
        }
    }

    /**
     * 获取可配置的小助手列表
     */
    @SaCheckLogin
    @GetMapping("/configurable")
    @Operation(summary = "获取可配置的小助手", description = "获取可配置的小助手列表")
    public R<List<Map<String, Object>>> getConfigurableAssistants() {
        try {
            var assistants = assistantService.getConfigurableAssistants();
            var result = assistants.stream()
                    .map(assistantService::buildAssistantConfig)
                    .toList();
            return R.ok(result);
        } catch (Exception e) {
            log.error("[Assistant] 获取可配置助手失败: {}", e.getMessage());
            return R.fail("获取可配置助手失败");
        }
    }

    /**
     * 获取小助手详情
     */
    @SaCheckLogin
    @GetMapping("/detail")
    @Operation(summary = "获取小助手详情", description = "根据ID获取小助手详细信息")
    public R<Map<String, Object>> getAssistantDetail(
            @Parameter(description = "小助手ID") @RequestParam(required = false) String assistantId) {
        try {
            var setting = assistantService.getAssistantById(assistantId);
            var config = assistantService.buildAssistantConfig(setting);
            return R.ok(config);
        } catch (Exception e) {
            log.error("[Assistant] 获取小助手详情失败: {}", e.getMessage());
            return R.fail("获取小助手详情失败");
        }
    }

    /**
     * 获取小助手配置
     */
    @SaCheckLogin
    @GetMapping("/config")
    @Operation(summary = "获取小助手配置", description = "获取当前用户的小助手配置信息")
    public R<Map<String, Object>> getAssistantConfig(
            @Parameter(description = "小助手ID") @RequestParam(required = false) String assistantId) {
        try {
            var setting = assistantService.getAssistantById(assistantId);
            var config = assistantService.buildAssistantConfig(setting);
            return R.ok(config);
        } catch (Exception e) {
            log.error("[Assistant] 获取配置失败: {}", e.getMessage());
            return R.fail("获取配置失败");
        }
    }

    /**
     * 获取接待人列表（转人工）
     */
    @SaCheckLogin
    @GetMapping("/receivers")
    @Operation(summary = "获取接待人列表", description = "获取可转接的人工客服列表")
    public R<List<Map<String, Object>>> getReceivers(
            @Parameter(description = "小助手ID") @RequestParam(required = false) String assistantId,
            @Parameter(description = "部门ID") @RequestParam(required = false) String deptId) {
        try {
            var receivers = assistantService.getReceivers(assistantId, deptId);
            return R.ok(receivers);
        } catch (Exception e) {
            log.error("[Assistant] 获取接待人失败: {}", e.getMessage());
            return R.fail("获取接待人失败");
        }
    }

    /**
     * 获取智能提示词
     */
    @SaCheckLogin
    @GetMapping("/tips")
    @Operation(summary = "获取智能提示词", description = "根据关键词获取快捷回复提示")
    public R<List<Map<String, Object>>> getTips(
            @Parameter(description = "关键词") @RequestParam String keyword,
            @Parameter(description = "小助手ID") @RequestParam(required = false) String assistantId) {
        try {
            var tips = assistantService.getTips(keyword, assistantId);
            return R.ok(tips);
        } catch (Exception e) {
            log.error("[Assistant] 获取提示词失败: {}", e.getMessage());
            return R.fail("获取提示词失败");
        }
    }

    /**
     * 获取自动回复
     */
    @SaCheckLogin
    @GetMapping("/reply")
    @Operation(summary = "获取自动回复", description = "根据关键词获取自动回复内容")
    public R<Map<String, Object>> getAutoReply(
            @Parameter(description = "关键词") @RequestParam String keyword,
            @Parameter(description = "小助手ID") @RequestParam(required = false) String assistantId) {
        try {
            var reply = assistantService.getAutoReply(keyword, assistantId);
            return R.ok(reply);
        } catch (Exception e) {
            log.error("[Assistant] 获取自动回复失败: {}", e.getMessage());
            return R.fail("获取自动回复失败");
        }
    }

    /**
     * 转人工
     */
    @SaCheckLogin
    @PostMapping("/transfer")
    @Operation(summary = "转人工", description = "将会话转接给人工客服")
    public R<Void> transferToHuman(
            @Parameter(description = "会话ID") @RequestParam String sessionId,
            @Parameter(description = "目标接待人ID") @RequestParam String receiverId,
            @Parameter(description = "小助手ID") @RequestParam(required = false) String assistantId,
            @Parameter(description = "转接原因") @RequestParam(required = false) String reason) {
        try {
            assistantService.transferToHuman(sessionId, receiverId, assistantId, reason);
            return R.ok("success");
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        } catch (Exception e) {
            log.error("[Assistant] 转人工失败: {}", e.getMessage());
            return R.fail("转人工失败: " + e.getMessage());
        }
    }

    /**
     * 结束咨询
     */
    @SaCheckLogin
    @PostMapping("/endConsult")
    @Operation(summary = "结束咨询", description = "结束当前的人工咨询会话")
    public R<Void> endConsult(
            @Parameter(description = "会话ID") @RequestParam String sessionId,
            @Parameter(description = "满意度评分 1-5") @RequestParam(required = false) Integer rating) {
        try {
            assistantService.endConsult(sessionId, rating);
            return R.ok("success");
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        } catch (Exception e) {
            log.error("[Assistant] 结束咨询失败: {}", e.getMessage());
            return R.fail("结束咨询失败: " + e.getMessage());
        }
    }

    /**
     * 满意度反馈
     */
    @SaCheckLogin
    @PostMapping("/feedback")
    @Operation(summary = "满意度反馈", description = "对人工客服的服务进行满意度评价")
    public R<Void> feedback(
            @Parameter(description = "会话ID") @RequestParam String sessionId,
            @Parameter(description = "满意度 1-5") @RequestParam Integer rating,
            @Parameter(description = "评价内容") @RequestParam(required = false) String comment,
            @Parameter(description = "问题解决") @RequestParam(required = false) Boolean resolved) {
        try {
            assistantService.submitFeedback(sessionId, rating, comment, resolved);
            return R.ok("success");
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        } catch (Exception e) {
            log.error("[Assistant] 提交反馈失败: {}", e.getMessage());
            return R.fail("提交反馈失败: " + e.getMessage());
        }
    }

    /**
     * 获取小助手设置
     */
    @SaCheckLogin
    @GetMapping("/setting")
    @Operation(summary = "获取小助手设置", description = "获取当前用户的小助手配置")
    public R<Map<String, Object>> getSetting(
            @Parameter(description = "小助手ID") @RequestParam(required = false) String assistantId) {
        try {
            var setting = assistantService.getAssistantById(assistantId);
            var config = assistantService.buildAssistantConfig(setting);
            return R.ok(config);
        } catch (Exception e) {
            log.error("[Assistant] 获取设置失败: {}", e.getMessage());
            return R.fail("获取设置失败");
        }
    }

    /**
     * 保存小助手设置
     */
    @SaCheckLogin
    @PostMapping("/setting")
    @Operation(summary = "保存小助手设置", description = "保存当前用户的小助手配置")
    public R<Void> saveSetting(
            @Parameter(description = "小助手ID") @RequestParam(required = false) String assistantId,
            @RequestBody JSONObject setting) {
        try {
            // 第二十波 im9：原新建 infrastructure 的 ImAssistantSettingPO 再交给
            // saveAssistantSetting(Object)——该入口实现只记一行日志、从不读入参字段，
            // 故把载体换成同字段的 domain 聚合 ImAssistantSetting（setter 名/类型逐字相同），
            // 响应与日志口径零变化，application 也不再跨模块引用 PO。
            var po = new ImAssistantSetting();
            if (assistantId != null) {
                po.setImAssistantSettingId(assistantId);
            }
            if (setting.containsKey("name")) po.setName(setting.getString("name"));
            if (setting.containsKey("help")) po.setHelp(setting.getString("help"));
            if (setting.containsKey("backgroundColour")) po.setBackgroundColour(setting.getString("backgroundColour"));
            if (setting.containsKey("leftBubbleColour")) po.setLeftBubbleColour(setting.getString("leftBubbleColour"));
            if (setting.containsKey("rightBubbleColour")) po.setRightBubbleColour(setting.getString("rightBubbleColour"));
            if (setting.containsKey("isOpen")) po.setIsOpenColumn(setting.getString("isOpen"));
            if (setting.containsKey("isHistory")) po.setIsHistory(setting.getString("isHistory"));

            assistantService.saveAssistantSetting(po);
            return R.ok("success");
        } catch (Exception e) {
            log.error("[Assistant] 保存设置失败: {}", e.getMessage());
            return R.fail("保存设置失败: " + e.getMessage());
        }
    }
}
