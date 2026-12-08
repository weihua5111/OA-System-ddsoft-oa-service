package org.flowengine.application.im.web;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.dto.GroupDTO;
import org.flowengine.application.im.dto.GroupFilePageDTO;
import org.flowengine.application.im.dto.GroupInviteDTO;
import org.flowengine.application.im.service.ImGroupApplicationService;
import org.flowengine.application.im.service.ImGroupFileService;
import org.flowengine.application.im.service.ImSessionApplicationService;
import org.flowengine.common.core.domain.R;
import org.flowengine.infrastructure.im.config.ImSecurityUtil;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * IM群组Controller
 * <p>
 * 高性能版群组接口 (/fe/im/group/*)
 * 对齐前端 API：
 * - /fe/im/group/create       - 创建群
 * - /fe/im/group/info        - 获取群信息
 * - /fe/im/group/members     - 获取群成员
 * - /fe/im/group/addMember   - 添加成员
 * - /fe/im/group/removeMember - 移除成员
 * - /fe/im/group/disband     - 解散群
 * - /fe/im/group/mute       - 禁言
 * - /fe/im/group/role      - 设置角色
 *
 */
@Slf4j
@Tag(name = "IM群组接口", description = "群组管理：创建、成员、禁言、解散")
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/fe/im/group")
public class ImGroupController {

    private final ImGroupApplicationService groupService;
    private final ImSessionApplicationService sessionService;
    private final ImGroupFileService groupFileService;
    private final ImSecurityUtil securityUtil;

    /**
     * 创建群聊
     */
    @SaCheckLogin
    @PostMapping("/create")
    @Operation(summary = "创建群聊", description = "创建新群聊，自动成为群主")
    public R<Map<String, Object>> createGroup(
            @Parameter(description = "群名称") @RequestParam String groupName,
            @Parameter(description = "成员ID列表（逗号分隔）") @RequestParam(required = false) String memberIds,
            @Parameter(description = "成员名称列表（逗号分隔）") @RequestParam(required = false) String memberNames,
            @Parameter(description = "群应用JSON（新建时选择的应用）") @RequestParam(required = false) String appListJson,
            @Parameter(description = "群文件夹ID") @RequestParam(required = false) String folderId,
            @Parameter(description = "群文件夹名称") @RequestParam(required = false) String folderName) {
        try {
            String groupId = groupService.createGroup(groupName, memberIds, appListJson, folderId, folderName);
            Map<String, Object> result = new HashMap<>();
            result.put("groupId", groupId);
            return R.ok(result);
        } catch (Exception e) {
            log.error("[Group] 创建群失败: {}", e.getMessage());
            return R.fail("创建群失败: " + e.getMessage());
        }
    }

    /**
     * 获取群信息
     */
    @SaCheckLogin
    @GetMapping("/info")
    @Operation(summary = "获取群信息", description = "根据群ID获取群详细信息")
    public R<GroupDTO> getGroupInfo(
            @Parameter(description = "群ID") @RequestParam String groupId) {
        try {
            GroupDTO group = groupService.getGroupInfo(groupId);
            if (group == null) {
                return R.fail("群不存在");
            }
            return R.ok(group);
        } catch (Exception e) {
            log.error("[Group] 获取群信息失败: {}", e.getMessage());
            return R.fail("获取群信息失败");
        }
    }

    /**
     * 获取群成员列表
     */
    @SaCheckLogin
    @GetMapping("/members")
    @Operation(summary = "获取群成员", description = "获取指定群的成员列表")
    public R<Map<String, Object>> getGroupMembers(
            @Parameter(description = "群ID") @RequestParam String groupId) {
        try {
            List<GroupDTO.GroupMemberDTO> members = groupService.getGroupMembers(groupId);
            Map<String, Object> result = new HashMap<>();
            result.put("list", members);
            return R.ok(result);
        } catch (Exception e) {
            log.error("[Group] 获取群成员失败: {}", e.getMessage());
            return R.fail("获取群成员失败");
        }
    }

    /**
     * 添加群成员
     */
    @SaCheckLogin
    @PostMapping("/addMember")
    @Operation(summary = "添加群成员", description = "邀请用户加入群聊")
    public R<Void> addMember(
            @Parameter(description = "群ID") @RequestParam String groupId,
            @Parameter(description = "成员ID列表（逗号分隔）") @RequestParam String memberIds,
            @Parameter(description = "成员名称列表（逗号分隔）") @RequestParam(required = false) String memberNames) {
        try {
            int result = groupService.appendGroupUser(groupId, memberIds, memberNames);
            if (result == 0) {
                return R.ok("success");
            }
            return R.fail("添加成员失败");
        } catch (Exception e) {
            log.error("[Group] 添加成员失败: {}", e.getMessage());
            return R.fail("添加成员失败: " + e.getMessage());
        }
    }

    /**
     * 移除群成员
     */
    @SaCheckLogin
    @PostMapping("/removeMember")
    @Operation(summary = "移除群成员", description = "将用户移出群聊（群主不能被移除）")
    public R<Void> removeMember(
            @Parameter(description = "群ID") @RequestParam String groupId,
            @Parameter(description = "目标用户ID") @RequestParam String targetUserId) {
        try {
            int result = groupService.deleteGroupUser(groupId, targetUserId);
            if (result == 0) {
                return R.ok("success");
            } else if (result == -2) {
                return R.fail("不能移除群主");
            }
            return R.fail("移除成员失败");
        } catch (Exception e) {
            log.error("[Group] 移除成员失败: {}", e.getMessage());
            return R.fail("移除成员失败: " + e.getMessage());
        }
    }

    /**
     * 解散群聊
     */
    @SaCheckLogin
    @DeleteMapping("/disband")
    @Operation(summary = "解散群聊", description = "解散指定群聊（仅群主可操作）")
    public R<Void> disbandGroup(
            @Parameter(description = "群ID") @RequestParam String groupId) {
        try {
            Long userId = securityUtil.getCurrentUserId();
            if (userId == null) {
                return R.fail("用户未登录");
            }
            groupService.deleteGroup(groupId, userId);
            log.info("[Group] 解散群: groupId={}, userId={}", groupId, userId);
            return R.ok("success");
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        } catch (Exception e) {
            log.error("[Group] 解散群失败: {}", e.getMessage());
            return R.fail("解散群失败: " + e.getMessage());
        }
    }

    /**
     * 更新群信息（名称/头像）
     */
    @SaCheckLogin
    @PutMapping("/update")
    @Operation(summary = "更新群信息", description = "修改群名称或头像")
    public R<Void> updateGroup(
            @Parameter(description = "群ID") @RequestParam String groupId,
            @Parameter(description = "群名称") @RequestParam(required = false) String groupName,
            @Parameter(description = "群头像URL") @RequestParam(required = false) String groupAvatar) {
        try {
            groupService.updateGroup(groupId, groupName, groupAvatar);
            return R.ok("success");
        } catch (Exception e) {
            log.error("[Group] 更新群信息失败: {}", e.getMessage());
            return R.fail("更新群信息失败: " + e.getMessage());
        }
    }

    /**
     * 设置群成员角色
     */
    @SaCheckLogin
    @PostMapping("/role")
    @Operation(summary = "设置群角色", description = "设置群成员的角色：1-群主 2-管理员 3-普通成员")
    public R<Void> setGroupRole(
            @Parameter(description = "群ID") @RequestParam String groupId,
            @Parameter(description = "用户ID列表（逗号分隔）") @RequestParam String userIds,
            @Parameter(description = "角色：1群主 2管理员 3成员") @RequestParam String position) {
        try {
            groupService.setGroupRole(groupId, userIds, position);
            return R.ok("success");
        } catch (Exception e) {
            log.error("[Group] 设置角色失败: {}", e.getMessage());
            return R.fail("设置角色失败: " + e.getMessage());
        }
    }

    /**
     * 转让群主
     */
    @SaCheckLogin
    @PostMapping("/transferOwner")
    @Operation(summary = "转让群主", description = "仅群主可操作，新群主必须是群成员；转让后原群主降为普通成员")
    public R<Void> transferOwner(
            @Parameter(description = "群ID") @RequestParam String groupId,
            @Parameter(description = "新群主用户ID") @RequestParam String newOwnerId) {
        try {
            groupService.transferOwner(groupId, newOwnerId);
            return R.ok("success");
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        } catch (Exception e) {
            log.error("[Group] 转让群主失败: {}", e.getMessage());
            return R.fail("转让群主失败: " + e.getMessage());
        }
    }

    /**
     * 群文件列表（群成员可见，分页）
     */
    @SaCheckLogin
    @GetMapping("/files")
    @Operation(summary = "群文件列表", description = "仅群成员可查看；按建群时绑定的群文件夹查询")
    public R<GroupFilePageDTO> listGroupFiles(
            @Parameter(description = "群ID") @RequestParam String groupId,
            @Parameter(description = "文件名关键字") @RequestParam(required = false) String keyword,
            @Parameter(description = "页码，从1开始") @RequestParam(defaultValue = "1") int pageNo,
            @Parameter(description = "每页条数，最大100") @RequestParam(defaultValue = "50") int pageSize) {
        try {
            return R.ok(groupFileService.listFiles(groupId, keyword, pageNo, pageSize));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        } catch (Exception e) {
            log.error("[Group] 查询群文件失败: {}", e.getMessage());
            return R.fail("查询群文件失败: " + e.getMessage());
        }
    }

    /**
     * 历史群文件回填（仅群主，幂等）
     */
    @SaCheckLogin
    @PostMapping("/files/backfill")
    @Operation(summary = "回填历史群文件", description = "把群聊天记录中的历史附件补登记到群文件夹，仅群主可操作")
    public R<Map<String, Object>> backfillGroupFiles(@Parameter(description = "群ID") @RequestParam String groupId) {
        try {
            int archived = groupFileService.backfill(groupId);
            Map<String, Object> data = new HashMap<>();
            data.put("archived", archived);
            return R.ok(data);
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        } catch (Exception e) {
            log.error("[Group] 历史群文件回填失败: {}", e.getMessage());
            return R.fail("历史群文件回填失败: " + e.getMessage());
        }
    }

    /**
     * 开启/关闭全员禁言（仅群主）
     */
    @SaCheckLogin
    @PostMapping("/allMute")
    @Operation(summary = "全员禁言", description = "仅群主可操作；开启后普通成员不能发言，群主和管理员不受限制")
    public R<Void> setAllMuted(
            @Parameter(description = "群ID") @RequestParam String groupId,
            @Parameter(description = "是否全员禁言") @RequestParam boolean allMuted) {
        try {
            groupService.setAllMuted(groupId, allMuted);
            return R.ok("success");
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        } catch (Exception e) {
            log.error("[Group] 设置全员禁言失败: {}", e.getMessage());
            return R.fail("设置全员禁言失败: " + e.getMessage());
        }
    }

    /**
     * 设置群成员禁言
     */
    @SaCheckLogin
    @PostMapping("/mute")
    @Operation(summary = "设置禁言", description = "设置群成员的禁言状态")
    public R<Void> setGroupMute(
            @Parameter(description = "群ID") @RequestParam String groupId,
            @Parameter(description = "用户ID") @RequestParam String userId,
            @Parameter(description = "是否禁言：0-否 1-是") @RequestParam String isEstoppel) {
        try {
            Long currentUserId = securityUtil.getCurrentUserId();
            if (currentUserId == null) {
                return R.fail("用户未登录");
            }
            // 检查权限：只有群主和管理员可以禁言
            GroupDTO groupInfo = groupService.getGroupById(groupId, currentUserId);
            if (groupInfo == null) {
                return R.fail("群不存在");
            }
            // 改调真正的禁言实现。
            // 原实现把禁言降级成了 setGroupRole(..., "muted")，而角色枚举里没有 "muted"，
            // 会被兜底成普通成员——等于「禁言不生效 + 顺手把对方的角色改掉」，
            // 对群主/管理员执行还会直接降级其权限，而接口照样返回 R.ok()。
            // muteMember 内部走 mute_end_time 列并自带「群主或管理员」校验。
            boolean mute = "1".equals(isEstoppel);
            groupService.muteMember(groupId, userId, mute);
            log.info("[Group] 设置禁言: groupId={}, userId={}, isEstoppel={}", groupId, userId, isEstoppel);
            return R.ok("success");
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        } catch (Exception e) {
            log.error("[Group] 设置禁言失败: {}", e.getMessage());
            return R.fail("设置禁言失败: " + e.getMessage());
        }
    }

    /**
     * 获取我的群列表
     */
    @SaCheckLogin
    @GetMapping("/list")
    @Operation(summary = "获取群列表", description = "获取当前用户所在的所有群")
    public R<List<GroupDTO>> getMyGroups() {
        try {
            return R.ok(groupService.getMyGroups());
        } catch (Exception e) {
            log.error("[Group] 获取群列表失败: {}", e.getMessage());
            return R.fail("获取群列表失败");
        }
    }

    /**
     * 获取可追加进群的用户列表
     */
    @SaCheckLogin
    @GetMapping("/availableMembers")
    @Operation(summary = "获取可添加用户", description = "获取可追加进群的用户列表（排除已在群的）")
    public R<List<GroupDTO.GroupMemberDTO>> getAvailableMembers(
            @Parameter(description = "群ID") @RequestParam String groupId) {
        try {
            return R.ok(groupService.getAppendGroupUser(groupId));
        } catch (Exception e) {
            log.error("[Group] 获取可添加用户失败: {}", e.getMessage());
            return R.fail("获取可添加用户失败");
        }
    }

    /**
     * 获取可建群的用户列表
     */
    @SaCheckLogin
    @GetMapping("/createCandidate")
    @Operation(summary = "获取建群候选用户", description = "获取可创建群聊的用户列表")
    public R<List<GroupDTO.GroupMemberDTO>> getCreateCandidate() {
        try {
            return R.ok(groupService.getAddGroupUserList());
        } catch (Exception e) {
            log.error("[Group] 获取建群候选失败: {}", e.getMessage());
            return R.fail("获取建群候选失败");
        }
    }

    /**
     * 退出群聊
     */
    @SaCheckLogin
    @PostMapping("/leave")
    @Operation(summary = "退出群聊", description = "普通成员退出群聊（群主不可退出，需先转让或解散）")
    public R<Void> leaveGroup(
            @Parameter(description = "群ID") @RequestParam String groupId) {
        try {
            groupService.leaveGroup(groupId);
            return R.ok("success");
        } catch (Exception e) {
            log.error("[Group] 退出群聊失败: {}", e.getMessage());
            return R.fail(e.getMessage());
        }
    }

    /**
     * 生成（或复用）群邀请链接
     * 20261206-chenweihua：群二维码/邀请链接入口，仅群主/管理员可生成
     */
    @SaCheckLogin
    @PostMapping("/invite/create")
    @Operation(summary = "生成群邀请链接", description = "仅群主/管理员；群已有有效邀请时复用同一条，避免分享出去的链接失效")
    public R<GroupInviteDTO> createInvite(
            @Parameter(description = "群ID") @RequestParam String groupId) {
        try {
            return R.ok(groupService.createGroupInvite(groupId));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        } catch (Exception e) {
            log.error("[Group] 生成群邀请链接失败: {}", e.getMessage());
            return R.fail("生成邀请链接失败: " + e.getMessage());
        }
    }

    /**
     * 查看邀请信息（扫码/打开链接后、确认入群前）
     */
    @SaCheckLogin
    @GetMapping("/invite/info")
    @Operation(summary = "查看群邀请信息", description = "凭 token 查看群名称/人数/邀请人，链接无效或过期时返回失败文案")
    public R<GroupInviteDTO> getInviteInfo(
            @Parameter(description = "邀请令牌") @RequestParam String token) {
        try {
            return R.ok(groupService.getGroupInviteInfo(token));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        } catch (Exception e) {
            log.error("[Group] 查询群邀请信息失败: {}", e.getMessage());
            return R.fail("查询邀请信息失败");
        }
    }

    /**
     * 凭邀请链接加入群聊（幂等）
     */
    @SaCheckLogin
    @PostMapping("/invite/join")
    @Operation(summary = "凭邀请链接入群", description = "已是群成员时直接返回群信息；成功后刷新群成员缓存并推送成员变更")
    public R<GroupInviteDTO> joinByInvite(
            @Parameter(description = "邀请令牌") @RequestParam String token) {
        try {
            return R.ok(groupService.joinGroupByInvite(token));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return R.fail(e.getMessage());
        } catch (Exception e) {
            log.error("[Group] 凭邀请入群失败: {}", e.getMessage());
            return R.fail("加入群聊失败: " + e.getMessage());
        }
    }
}
