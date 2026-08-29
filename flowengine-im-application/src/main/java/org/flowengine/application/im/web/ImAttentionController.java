package org.flowengine.application.im.web;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.service.ImAttentionApplicationService;
import org.flowengine.common.result.R;
import org.flowengine.infrastructure.im.config.ImSecurityUtil;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 20260426-陈伟华-IM关注/好友Controller
 * <p>
 * 高性能版关注接口 (/fe/im/attention/*)
 * 对齐前端 API：
 * - /fe/im/attention/add      - 添加关注
 * - /fe/im/attention/remove  - 取消关注
 * - /fe/im/attention/list    - 获取关注列表
 * - /fe/im/attention/session - 移除会话
 *
 * @author ChenWeihua, FlowEngine
 */
@Slf4j
@Tag(name = "IM关注/好友接口", description = "关注关系管理：添加、取消、列表")
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/fe/im/attention")
public class ImAttentionController {

    private final ImAttentionApplicationService attentionService;
    private final ImSecurityUtil securityUtil;

    /**
     * 添加关注
     */
    @SaCheckLogin
    @PostMapping("/add")
    @Operation(summary = "添加关注", description = "关注指定用户，同时创建会话")
    public R<Void> addAttention(
            @Parameter(description = "目标用户ID") @RequestParam String toUserId) {
        try {
            attentionService.addAttention(toUserId);
            return R.ok();
        } catch (Exception e) {
            log.error("[Attention] 添加关注失败: {}", e.getMessage());
            return R.fail("添加关注失败: " + e.getMessage());
        }
    }

    /**
     * 取消关注
     */
    @SaCheckLogin
    @DeleteMapping("/remove")
    @Operation(summary = "取消关注", description = "取消对指定用户的关注")
    public R<Void> deleteAttention(
            @Parameter(description = "目标用户ID") @RequestParam String toUserId) {
        try {
            attentionService.deleteAttention(toUserId);
            return R.ok();
        } catch (Exception e) {
            log.error("[Attention] 取消关注失败: {}", e.getMessage());
            return R.fail("取消关注失败: " + e.getMessage());
        }
    }

    /**
     * 获取关注列表
     */
    @SaCheckLogin
    @GetMapping("/list")
    @Operation(summary = "获取关注列表", description = "获取当前用户关注的所有用户列表")
    public R<List<org.flowengine.application.im.dto.AttentionDTO>> getAttentionList() {
        try {
            String userId = getCurrentUserIdStr();
            if (userId == null) {
                return R.ok(List.of());
            }
            return R.ok(attentionService.getAttentionList(userId));
        } catch (Exception e) {
            log.error("[Attention] 获取关注列表失败: {}", e.getMessage());
            return R.fail("获取关注列表失败");
        }
    }

    /**
     * 移除会话
     */
    @SaCheckLogin
    @DeleteMapping("/session")
    @Operation(summary = "移除会话", description = "从会话列表移除与指定用户的会话（不取消关注）")
    public R<Void> removeSession(
            @Parameter(description = "目标用户ID") @RequestParam String toUserId) {
        try {
            attentionService.removeSession(toUserId);
            return R.ok();
        } catch (Exception e) {
            log.error("[Attention] 移除会话失败: {}", e.getMessage());
            return R.fail("移除会话失败: " + e.getMessage());
        }
    }

    private String getCurrentUserIdStr() {
        try {
            Object result = Class.forName("org.flowengine.common.satoken.utils.LoginHelper")
                .getMethod("getUserId")
                .invoke(null);
            return result != null ? String.valueOf(result) : null;
        } catch (Exception e) {
            return null;
        }
    }
}
