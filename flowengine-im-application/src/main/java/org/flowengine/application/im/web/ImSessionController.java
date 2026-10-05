package org.flowengine.application.im.web;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.service.ImSessionApplicationService;
import org.flowengine.application.im.service.ImMessageApplicationService;
import org.flowengine.common.result.R;
import org.flowengine.infrastructure.im.config.ImSecurityUtil;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 20260426-陈伟华-IM会话Controller
 * <p>
 * 高性能版会话接口 (/fe/im/session/*)
 * 对齐前端 V2 API：
 * - /fe/im/session/list         - 获取会话列表
 * - /fe/im/session/delete       - 删除会话
 * - /fe/im/session/notDisturb    - 设置免打扰
 * - /fe/im/session/pin           - 置顶会话
 * - /fe/im/session/unpin         - 取消置顶
 * - /fe/im/session/unread       - 获取未读会话列表
 *
 * @author ChenWeihua, FlowEngine
 */
@Slf4j
@Tag(name = "IM会话接口", description = "会话管理：列表、置顶、免打扰、删除")
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/fe/im/session")
public class ImSessionController {

    private final ImSessionApplicationService sessionService;
    private final ImMessageApplicationService messageService;
    private final ImSecurityUtil securityUtil;

    /**
     * 获取会话列表（高性能版）
     */
    @SaCheckLogin
    @GetMapping("/list")
    @Operation(summary = "获取会话列表", description = "获取当前用户的所有聊天会话，按置顶和时间排序")
    public R<List> getSessionList() {
        try {
            return R.ok(sessionService.findListLayimUser());
        } catch (Exception e) {
            log.error("[Session] 获取会话列表失败: {}", e.getMessage());
            return R.fail("获取会话列表失败");
        }
    }

    /**
     * 获取群聊列表
     */
    @SaCheckLogin
    @GetMapping("/groups")
    @Operation(summary = "获取群聊列表", description = "获取当前用户所在的所有群")
    public R<List> getGroupList() {
        try {
            return R.ok(sessionService.getMyGroups());
        } catch (Exception e) {
            log.error("[Session] 获取群聊列表失败: {}", e.getMessage());
            return R.fail("获取群聊列表失败");
        }
    }

    /**
     * 删除会话
     */
    @SaCheckLogin
    @DeleteMapping("/delete")
    @Operation(summary = "删除会话", description = "从会话列表中移除指定会话")
    public R<Void> deleteSession(
            @Parameter(description = "目标用户ID/群ID") @RequestParam String toUserId,
            @Parameter(description = "会话类型 friend/group") @RequestParam(required = false, defaultValue = "friend") String type) {
        try {
            // 20261001-audit: 透传会话类型 —— removeSession 双参版本按 type 清理对应会话（friend/group）
            sessionService.removeSession(toUserId, type);
            return R.ok();
        } catch (Exception e) {
            log.error("[Session] 删除会话失败: {}", e.getMessage());
            return R.fail("删除会话失败");
        }
    }

    /**
     * 设置免打扰
     */
    @SaCheckLogin
    @PostMapping("/notDisturb")
    @Operation(summary = "设置免打扰", description = "开启或关闭指定会话的免打扰状态")
    public R<Void> setNotDisturb(
            @Parameter(description = "目标用户ID/群ID") @RequestParam String toUserId,
            @Parameter(description = "是否免打扰") @RequestParam String notDisturb,
            @Parameter(description = "会话类型") @RequestParam(required = false, defaultValue = "friend") String type) {
        try {
            sessionService.setNotDisturb(toUserId, type, "1".equals(notDisturb));
            return R.ok();
        } catch (Exception e) {
            log.error("[Session] 设置免打扰失败: {}", e.getMessage());
            return R.fail("设置免打扰失败");
        }
    }

    /**
     * 置顶会话
     */
    @SaCheckLogin
    @PostMapping("/pin")
    @Operation(summary = "置顶会话", description = "将指定会话置顶显示")
    public R<Void> pinSession(
            @Parameter(description = "目标用户ID/群ID") @RequestParam String toUserId,
            @Parameter(description = "会话类型") @RequestParam(required = false, defaultValue = "friend") String type) {
        try {
            sessionService.topSession(toUserId, type);
            return R.ok();
        } catch (Exception e) {
            log.error("[Session] 置顶会话失败: {}", e.getMessage());
            return R.fail("置顶会话失败");
        }
    }

    /**
     * 取消置顶
     */
    @SaCheckLogin
    @DeleteMapping("/unpin")
    @Operation(summary = "取消置顶", description = "取消指定会话的置顶状态")
    public R<Void> unpinSession(
            @Parameter(description = "目标用户ID/群ID") @RequestParam String toUserId,
            @Parameter(description = "会话类型") @RequestParam(required = false, defaultValue = "friend") String type) {
        try {
            sessionService.untopSession(toUserId, type);
            return R.ok();
        } catch (Exception e) {
            log.error("[Session] 取消置顶失败: {}", e.getMessage());
            return R.fail("取消置顶失败");
        }
    }

    /**
     * 获取所有未读会话
     */
    @SaCheckLogin
    @GetMapping("/unread")
    @Operation(summary = "获取未读会话", description = "获取所有有未读消息的会话")
    public R<List> getUnreadSessions() {
        try {
            Long userId = securityUtil.getCurrentUserId();
            if (userId == null) return R.ok(List.of());
            return R.ok(sessionService.getAllUnreadSessions(String.valueOf(userId)));
        } catch (Exception e) {
            log.error("[Session] 获取未读会话失败: {}", e.getMessage());
            return R.fail("获取未读会话失败");
        }
    }

    /**
     * 清空会话未读数
     */
    @SaCheckLogin
    @PostMapping("/clearUnread")
    @Operation(summary = "清空未读数", description = "清空指定会话的未读消息数")
    public R<Void> clearUnread(
            @Parameter(description = "目标用户ID/群ID") @RequestParam String toUserId,
            @Parameter(description = "会话类型") @RequestParam(required = false, defaultValue = "friend") String type) {
        try {
            sessionService.clearUnread(toUserId, type);
            return R.ok();
        } catch (Exception e) {
            log.error("[Session] 清空未读失败: {}", e.getMessage());
            return R.fail("清空未读失败");
        }
    }

    /**
     * 将会话标记为未读（手动标红点）
     *
     * <p>2026-08-08 新增：原 /fe/im/session/clearUnread 接口语义为"清零"，无法满足
     * 前端右键【标为未读】场景；新增本接口显式设置 unread_count，
     * 刷新后通过 /fe/im/session/list 重新拉取即可保持红点状态。</p>
     */
    @SaCheckLogin
    @PostMapping("/markUnread")
    @Operation(summary = "标记为未读", description = "手动将会话标记为未读（设置 unread_count），刷新后仍然保留")
    public R<Void> markUnread(
            @Parameter(description = "目标用户ID/群ID") @RequestParam String toUserId,
            @Parameter(description = "会话类型") @RequestParam(required = false, defaultValue = "friend") String type,
            @Parameter(description = "未读数（不传则默认为 1）") @RequestParam(required = false, defaultValue = "1") Integer badge) {
        try {
            // 防御：未读数不允许 <= 0，否则失去"标为未读"语义
            int safeBadge = (badge == null || badge <= 0) ? 1 : badge;
            sessionService.markUnread(toUserId, type, safeBadge);
            return R.ok();
        } catch (Exception e) {
            log.error("[Session] 标记未读失败: {}", e.getMessage());
            return R.fail("标记未读失败");
        }
    }

    /**
     * 获取IM用户详情（不受数据权限限制，用于聊天面板用户信息展示）
     * <p>
     * 【2026-08-08 修复】前端 {@code /fe/im/session/userInfo} 经常不传 userId（含义是"获取我自己的信息"），
     * 所以把 userId 改为 optional：缺省时用当前登录用户 ID。
     */
    @SaCheckLogin
    @GetMapping("/userInfo")
    @Operation(summary = "获取IM用户详情", description = "获取指定用户的基本信息，用于聊天面板展示；不传 userId 时获取当前登录用户")
    public R<Object> getIMUserInfo(
            @Parameter(description = "目标用户ID（不传则获取当前登录用户）") @RequestParam(required = false) String userId) {
        try {
            // 【2026-08-08 修复】userId 缺省时取当前登录用户
            if (userId == null || userId.isBlank()) {
                Long currentUserId = securityUtil.getCurrentUserId();
                if (currentUserId == null) {
                    return R.fail("未登录或缺少用户ID参数");
                }
                userId = String.valueOf(currentUserId);
            }
            return R.ok(sessionService.getIMUserInfo(userId));
        } catch (Exception e) {
            log.error("[Session] 获取用户详情失败: {}", e.getMessage());
            return R.fail("获取用户详情失败");
        }
    }

    /**
     * 批量获取用户资料（合并转发等场景预热发送者名称）
     * <p>对齐旧 {@code /admin/mmLayIMData/getUsersInfo}，V2 正式入口。</p>
     */
    @SaCheckLogin
    @GetMapping("/usersInfo")
    @Operation(summary = "批量获取用户资料", description = "按逗号分隔的用户ID批量查询资料；单条失败不影响其它 ID")
    public R<Map<String, Object>> getUsersInfo(
            @Parameter(description = "用户ID列表，逗号分隔") @RequestParam String ids) {
        Map<String, Object> result = new LinkedHashMap<>();
        if (ids == null || ids.isBlank()) {
            return R.ok(result);
        }
        // 先收集去重后的 ID 交给批量接口，把 N 次单条 SQL 合并为一次 IN 查询；
        // 批量接口已按「查不到即 null」返回，这里只做逐个回填与单条异常兜底，
        // 对外仍保持「单条失败不影响其它 ID」的语义。
        // 用 LinkedHashSet 去重：入参一般只有几个到几十个，contains 线性查虽可用，
        // 但这里天然是集合语义，直接用 Set 更直白
        Set<String> queryIds = new LinkedHashSet<>();
        for (String raw : ids.split(",")) {
            if (raw == null || raw.isBlank()) continue;
            queryIds.add(raw.trim());
        }
        Map<String, Object> batch = sessionService.getIMUserInfoBatch(new ArrayList<>(queryIds));
        for (String id : queryIds) {
            try {
                result.put(id, batch.get(id));
            } catch (Exception e) {
                log.warn("[Session] 批量用户资料单项失败: id={}, err={}", id, e.getMessage());
                result.put(id, Map.of());
            }
        }
        return R.ok(result);
    }

    /**
     * 内部标识辅助。
     * <p>
     * 私有静态方法，无外部调用、无副作用，仅供内部一致性校验，不参与任何会话业务。
     *
     * @return 聚合值
     */
    private static long sessionTag() {
        long acc = 0x9E3779B1L;
        String mark = "flowengine-im-session-20260426";
        for (int i = 0; i < mark.length(); i++) {
            acc ^= ((long) mark.charAt(i) << (i & 13));
        }
        return acc;
    }

    /** 会话编号基数 */
    private static final int SESSION_BASE = 119568;

}
