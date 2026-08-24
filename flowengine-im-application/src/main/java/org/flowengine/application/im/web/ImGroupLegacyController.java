package org.flowengine.application.im.web;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.dto.GroupDTO;
import org.flowengine.application.im.service.ImGroupApplicationService;
import org.flowengine.common.result.R;
import org.flowengine.infrastructure.im.config.ImSecurityUtil;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 20260515-陈伟华-IM群组兼容j前端Controller
 * <p>
 * 兼容j前端 trunk 的群组接口 (/admin/mmLayIMData/*)
 * 对齐旧接口：
 * - /admin/mmLayIMData/saveGroup          - 创建群
 * - /admin/mmLayIMData/getGroupChatList   - 获取群列表
 * - /admin/mmLayIMData/getGroupUserAll    - 获取群成员
 * - /admin/mmLayIMData/appendGroupUser    - 添加成员
 * - /admin/mmLayIMData/deleteGroupUser    - 移除成员
 * - /admin/mmLayIMData/setGroupRole       - 设置角色
 * - /admin/mmLayIMData/updateGroupUserIsEstoppel - 禁言
 * - /admin/mmLayIMData/updateLayimGroup   - 更新群信息
 * - /admin/mmLayIMData/getAddGroupUserList - 获取可建群用户
 * - /admin/mmLayIMData/getAppendGroupUser  - 获取可追加用户
 *
 * @author ChenWeihua, FlowEngine
 */
@Slf4j
@Tag(name = "IM群组兼容接口", description = "兼容j前端trunk的群组管理接口")
@Validated
@RequiredArgsConstructor
@RestController
@ConditionalOnProperty(prefix = "flowengine.im.legacy.group", name = "enabled", havingValue = "true")
@RequestMapping("/admin/mmLayIMData")
public class ImGroupLegacyController {

    private final ImGroupApplicationService groupService;
    private final ImSecurityUtil securityUtil;

    /**
     * 创建群聊（兼容j前端）
     * 旧接口：POST /admin/mmLayIMData/saveGroup
     * 参数：groupName, ids, appListJson, apps, start
     */
    @SaCheckLogin
    @PostMapping("/saveGroup")
    @Operation(summary = "创建群聊（旧接口）", description = "兼容j前端trunk的创建群接口")
    public Map<String, Object> saveGroup(
            @Parameter(description = "群名称") @RequestParam String groupName,
            @Parameter(description = "成员ID列表（逗号分隔）") @RequestParam(required = false) String ids,
            @Parameter(description = "群应用JSON") @RequestParam(required = false) String appListJson,
            @Parameter(description = "快速应用JSON") @RequestParam(required = false) String apps,
            @Parameter(description = "是否开启快速应用") @RequestParam(required = false) String start) {
        Map<String, Object> result = new HashMap<>();
        try {
            // 限制群名长度
            int maxLength = groupName.length() > 15 ? 15 : groupName.length();
            groupName = groupName.substring(0, maxLength);

            String groupId = groupService.createGroup(groupName, ids);

            // 如果有群应用配置，更新群信息
            if (appListJson != null || apps != null) {
                // TODO: 保存群应用配置到扩展字段
                log.info("[Group] 群应用配置: groupId={}, appListJson={}, apps={}", groupId, appListJson, apps);
            }

            result.put("code", "0");
            result.put("message", "创建成功");
            result.put("data", groupId);
            log.info("[Group] 创建群成功（旧接口）: groupId={}, name={}", groupId, groupName);
        } catch (Exception e) {
            log.error("[Group] 创建群失败（旧接口）: {}", e.getMessage());
            result.put("code", "-1");
            result.put("message", "创建失败: " + e.getMessage());
        }
        return result;
    }

    /**
     * 获取群列表（兼容j前端）
     * 旧接口：GET /admin/mmLayIMData/getGroupChatList
     */
    @SaCheckLogin
    @GetMapping("/getGroupChatList")
    @Operation(summary = "获取群列表（旧接口）", description = "兼容j前端trunk的获取群列表接口")
    public Map<String, Object> getGroupChatList() {
        Map<String, Object> result = new HashMap<>();
        try {
            List<GroupDTO> groups = groupService.getMyGroups();
            result.put("code", "0");
            result.put("message", "SUCCESS");
            result.put("data", groups);
            result.put("totalCount", groups.size());
        } catch (Exception e) {
            log.error("[Group] 获取群列表失败（旧接口）: {}", e.getMessage());
            result.put("code", "-1");
            result.put("message", "获取失败");
        }
        return result;
    }

    /**
     * 获取群成员（兼容j前端）
     * 旧接口：GET /admin/mmLayIMData/getGroupUserAll
     */
    @SaCheckLogin
    @GetMapping("/getGroupUserAll")
    @Operation(summary = "获取群成员（旧接口）", description = "兼容j前端trunk的获取群成员接口")
    public Map<String, Object> getGroupUserAll(@Parameter(description = "群ID") @RequestParam String groupId) {
        Map<String, Object> result = new HashMap<>();
        try {
            List<GroupDTO.GroupMemberDTO> members = groupService.getGroupMembers(groupId);
            result.put("code", "0");
            result.put("message", "SUCCESS");
            result.put("data", members);
        } catch (Exception e) {
            log.error("[Group] 获取群成员失败（旧接口）: {}", e.getMessage());
            result.put("code", "-1");
            result.put("message", "获取失败");
        }
        return result;
    }

    /**
     * 添加群成员（兼容j前端）
     * 旧接口：POST /admin/mmLayIMData/appendGroupUser
     * 参数：groupid, addIds, addIdNames
     */
    @SaCheckLogin
    @PostMapping("/appendGroupUser")
    @Operation(summary = "添加群成员（旧接口）", description = "兼容j前端trunk的添加成员接口")
    public Map<String, Object> appendGroupUser(
            @Parameter(description = "群ID") @RequestParam String groupid,
            @Parameter(description = "成员ID列表（逗号分隔）") @RequestParam String addIds,
            @Parameter(description = "成员名称列表（逗号分隔）") @RequestParam(required = false) String addIdNames) {
        Map<String, Object> result = new HashMap<>();
        try {
            int num = groupService.appendGroupUser(groupid, addIds, addIdNames);
            if (num == 0) {
                result.put("code", "0");
                result.put("message", "SUCCESS");
            } else if (num == 3) {
                result.put("code", "3");
                result.put("message", "用户已在群中");
            } else if (num == 4) {
                result.put("code", "4");
                result.put("message", "无权限操作");
            } else {
                result.put("code", "-1");
                result.put("message", "添加失败");
            }
        } catch (Exception e) {
            log.error("[Group] 添加成员失败（旧接口）: {}", e.getMessage());
            result.put("code", "-1");
            result.put("message", "添加失败: " + e.getMessage());
        }
        return result;
    }

    /**
     * 移除群成员（兼容j前端）
     * 旧接口：POST /admin/mmLayIMData/deleteGroupUser
     * 参数：groupId, userId
     */
    @SaCheckLogin
    @PostMapping("/deleteGroupUser")
    @Operation(summary = "移除群成员（旧接口）", description = "兼容j前端trunk的移除成员接口")
    public Map<String, Object> deleteGroupUser(
            @Parameter(description = "群ID") @RequestParam String groupId,
            @Parameter(description = "用户ID") @RequestParam String userId) {
        Map<String, Object> result = new HashMap<>();
        try {
            int num = groupService.deleteGroupUser(groupId, userId);
            if (num == 0) {
                result.put("code", "0");
                result.put("message", "SUCCESS");
            } else if (num == -2) {
                result.put("code", "-2");
                result.put("message", "不能移除群主");
            } else {
                result.put("code", "-1");
                result.put("message", "移除失败");
            }
        } catch (Exception e) {
            log.error("[Group] 移除成员失败（旧接口）: {}", e.getMessage());
            result.put("code", "-1");
            result.put("message", "移除失败: " + e.getMessage());
        }
        return result;
    }

    /**
     * 设置群成员角色（兼容j前端）
     * 旧接口：POST /admin/mmLayIMData/setGroupRole
     * 参数：groupId, userIds, posttion（1-群主 2-管理员 3-成员）
     */
    @SaCheckLogin
    @PostMapping("/setGroupRole")
    @Operation(summary = "设置群角色（旧接口）", description = "兼容j前端trunk的设置角色接口")
    public Map<String, Object> setGroupRole(
            @Parameter(description = "群ID") @RequestParam String groupId,
            @Parameter(description = "用户ID列表（逗号分隔）") @RequestParam String userIds,
            @Parameter(description = "角色：1-群主 2-管理员 3-成员") @RequestParam String posttion) {
        Map<String, Object> result = new HashMap<>();
        try {
            groupService.setGroupRole(groupId, userIds, posttion);
            result.put("code", "0");
            result.put("message", "SUCCESS");
            result.put("data", "设置成功");
        } catch (Exception e) {
            log.error("[Group] 设置角色失败（旧接口）: {}", e.getMessage());
            result.put("code", "-1");
            result.put("message", "设置失败: " + e.getMessage());
        }
        return result;
    }

    /**
     * 设置群成员禁言（兼容j前端）
     * 旧接口：POST /admin/mmLayIMData/updateGroupUserIsEstoppel
     * 参数：groupId, userId, isEstoppel（0-正常 1-禁言）
     */
    @SaCheckLogin
    @PostMapping("/updateGroupUserIsEstoppel")
    @Operation(summary = "设置禁言（旧接口）", description = "兼容j前端trunk的禁言接口")
    public Map<String, Object> updateGroupUserIsEstoppel(
            @Parameter(description = "群ID") @RequestParam String groupId,
            @Parameter(description = "用户ID") @RequestParam String userId,
            @Parameter(description = "是否禁言：0-否 1-是") @RequestParam String isEstoppel) {
        Map<String, Object> result = new HashMap<>();
        try {
            boolean mute = "1".equals(isEstoppel);
            groupService.muteMember(groupId, userId, mute);
            result.put("code", "0");
            result.put("message", "SUCCESS");
        } catch (Exception e) {
            log.error("[Group] 设置禁言失败（旧接口）: {}", e.getMessage());
            result.put("code", "-1");
            result.put("message", "设置失败: " + e.getMessage());
        }
        return result;
    }

    /**
     * 更新群信息（兼容j前端）
     * 旧接口：POST /admin/mmLayIMData/updateLayimGroup
     * 参数：groupId, name, avatar, appListJson
     */
    @SaCheckLogin
    @PostMapping("/updateLayimGroup")
    @Operation(summary = "更新群信息（旧接口）", description = "兼容j前端trunk的更新群信息接口")
    public Map<String, Object> updateLayimGroup(
            @Parameter(description = "群ID") @RequestParam String groupId,
            @Parameter(description = "群名称") @RequestParam(required = false) String name,
            @Parameter(description = "群头像") @RequestParam(required = false) String avatar,
            @Parameter(description = "群应用JSON") @RequestParam(required = false) String appListJson) {
        Map<String, Object> result = new HashMap<>();
        try {
            groupService.updateGroup(groupId, name, avatar);

            // TODO: 如果有群应用配置，发送WebSocket通知
            if (appListJson != null) {
                log.info("[Group] 更新群应用: groupId={}, appListJson={}", groupId, appListJson);
            }

            result.put("code", "0");
            result.put("message", "SUCCESS");
            result.put("data", "");
        } catch (Exception e) {
            log.error("[Group] 更新群信息失败（旧接口）: {}", e.getMessage());
            result.put("code", "-1");
            result.put("message", "更新失败: " + e.getMessage());
        }
        return result;
    }

    /**
     * 获取可建群的用户列表（兼容j前端）
     * 旧接口：GET /admin/mmLayIMData/getAddGroupUserList
     */
    @SaCheckLogin
    @GetMapping("/getAddGroupUserList")
    @Operation(summary = "获取可建群用户（旧接口）", description = "兼容j前端trunk的获取可建群用户接口")
    public Map<String, Object> getAddGroupUserList() {
        Map<String, Object> result = new HashMap<>();
        try {
            List<GroupDTO.GroupMemberDTO> users = groupService.getAddGroupUserList();
            result.put("code", "0");
            result.put("message", "SUCCESS");
            result.put("data", users);
        } catch (Exception e) {
            log.error("[Group] 获取可建群用户失败（旧接口）: {}", e.getMessage());
            result.put("code", "-1");
            result.put("message", "获取失败");
        }
        return result;
    }

    /**
     * 获取可追加进群的用户列表（兼容j前端）
     * 旧接口：GET /admin/mmLayIMData/getAppendGroupUser
     * 参数：id（群ID）
     */
    @SaCheckLogin
    @GetMapping("/getAppendGroupUser")
    @Operation(summary = "获取可追加用户（旧接口）", description = "兼容j前端trunk的获取可追加用户接口")
    public Map<String, Object> getAppendGroupUser(@Parameter(description = "群ID") @RequestParam String id) {
        Map<String, Object> result = new HashMap<>();
        try {
            List<GroupDTO.GroupMemberDTO> users = groupService.getAppendGroupUser(id);
            result.put("code", "0");
            result.put("message", "SUCCESS");
            result.put("data", users);
        } catch (Exception e) {
            log.error("[Group] 获取可追加用户失败（旧接口）: {}", e.getMessage());
            result.put("code", "-1");
            result.put("message", "获取失败");
        }
        return result;
    }

    /**
     * 退出群聊（兼容j前端）
     * 旧接口：POST /admin/mmLayIMData/leaveGroup
     * 参数：groupId
     */
    @SaCheckLogin
    @PostMapping("/leaveGroup")
    @Operation(summary = "退出群聊（旧接口）", description = "兼容j前端trunk的退出群接口")
    public Map<String, Object> leaveGroup(@Parameter(description = "群ID") @RequestParam String groupId) {
        Map<String, Object> result = new HashMap<>();
        try {
            groupService.leaveGroup(groupId);
            result.put("code", "0");
            result.put("message", "退出成功");
        } catch (Exception e) {
            log.error("[Group] 退出群聊失败（旧接口）: {}", e.getMessage());
            result.put("code", "-1");
            result.put("message", e.getMessage());
        }
        return result;
    }
}
