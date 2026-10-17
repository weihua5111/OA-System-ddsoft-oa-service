package org.flowengine.application.im.web;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.stp.StpUtil;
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
        // 20261016-chenweihua-安全加固：取登录用户必须放在 try 之外，否则 NotLoginException 会被
        // catch (Exception) 吞掉再回 200，未登录状态依旧被掩盖。
        String userId = requireLoginUserId();
        try {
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

    /**
     * 取当前登录用户 ID，取不到即视为未登录。
     *
     * <p>20261016-chenweihua-安全加固：原实现用 {@code Class.forName} 反射调 {@code LoginHelper.getUserId()}，
     * 任何异常都被 catch 后返回 null，上层再用「200 + 空列表」兜底，等于把「未登录」伪装成「没有关注任何人」，
     * 前端无法区分登录过期。这里改用已注入的 {@code ImSecurityUtil}，取不到直接抛 401。</p>
     *
     * <p>本项目 Sa-Token 的 {@code NotLoginException} 没有单参构造，必须带 loginType + type，
     * 由全局 handler 映射成 401。</p>
     *
     * @author chenweihua @date 2026-10-16
     */
    private String requireLoginUserId() {
        Long userId = securityUtil.getCurrentUserId();
        if (userId == null) {
            throw new NotLoginException("未登录", StpUtil.getLoginType(), NotLoginException.NOT_TOKEN);
        }
        return String.valueOf(userId);
    }
}
