package org.flowengine.application.im.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.dto.GroupDTO;
import org.flowengine.application.im.dto.GroupInviteDTO;
import org.flowengine.application.im.service.ImGroupApplicationService;
import org.flowengine.application.im.service.ImGroupNotificationService;
import org.flowengine.application.im.service.ImMessageAuditLogService;
import org.flowengine.im.domain.model.aggregate.ImGroup;
import org.flowengine.im.domain.model.aggregate.ImGroupInvite;
import org.flowengine.im.domain.model.aggregate.ImGroupMember;
import org.flowengine.im.domain.model.value.GroupPosition;
import org.flowengine.im.domain.repository.GroupRepository;
import org.flowengine.im.domain.repository.ImGroupInviteRepository;
import org.flowengine.im.domain.repository.ImGroupMemberRepository;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.infrastructure.im.config.ImClusterPushBridge;
import org.flowengine.infrastructure.im.config.ImGroupMemberCacheService;
import org.flowengine.infrastructure.im.config.ImSecurityUtil;
import org.flowengine.infrastructure.im.config.ImSseService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * IM群组应用服务实现
 * 补齐完整实现：创建群、成员列表、更新群、加人、删人、角色、禁言
 *
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImGroupApplicationServiceImpl implements ImGroupApplicationService {

    private final GroupRepository groupRepository;
    private final ImGroupMemberRepository memberRepository;
    private final ImSecurityUtil securityUtil;
    private final ImGroupNotificationService notificationService;
    /** 群管理操作审计（异步写库，异常不影响主流程） */
    private final ImMessageAuditLogService auditLogService;
    private final ImGroupMemberCacheService groupMemberCacheService;
    /** G2-42 新增：本地 SSE 群成员缓存同步 + 集群广播（收敛多实例 SSE 群广播白名单） */
    private final ImSseService sseService;
    private final ImClusterPushBridge clusterPushBridge;
    /** 成员展示名取自 sys_user，不再落 "用户+ID" 占位名（口径同会话列表）。 */
    private final JdbcTemplate jdbcTemplate;
    /** 群邀请链接（二维码入群）仓储，20261206-chenweihua */
    private final ImGroupInviteRepository inviteRepository;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String createGroup(String groupName, String memberIds, String appListJson,
                              String folderId, String folderName) {
        // 生成群ID、保存群信息、添加创建者和成员
        Long currentUserId = getCurrentUserId();
        if (currentUserId == null) {
            throw new IllegalStateException("用户未登录");
        }

        String groupId = UUID.randomUUID().toString().replace("-", "");
        String tenantId = getTenantId();

        // 创建群聚合根
        ImGroup group = ImGroup.create(
            groupName,
            null, // 群头像
            String.valueOf(System.currentTimeMillis() % 100000), // 群号
            String.valueOf(currentUserId),
            getCurrentUsername(),
            null, // 创建者头像
            tenantId
        );
        group.setGroupId(groupId);
        group.enable();
        // 保存新建群时选择的应用与群文件夹，供群信息面板展示。
        // 空值不写入（保持 null），避免把空串落库后前端误判成「已配置」。
        if (appListJson != null && !appListJson.isBlank()) {
            group.setAppListJson(appListJson);
        }
        if (folderId != null && !folderId.isBlank()) {
            group.setFolderId(folderId);
        }
        if (folderName != null && !folderName.isBlank()) {
            group.setFolderName(folderName);
        }

        // 保存群
        groupRepository.save(group);
        log.info("[Group] 群已创建: groupId={}, name={}, creator={}", groupId, groupName, currentUserId);

        // 添加创建者为群主
        ImGroupMember owner = ImGroupMember.join(
            groupId,
            currentUserId,
            getCurrentUsername(),
            null,
            GroupPosition.OWNER
        );
        owner.setId(UUID.randomUUID().toString().replace("-", ""));
        owner.setCreateTime(LocalDateTime.now());
        // 显式写 tenant_id，不依赖 MP 租户拦截器兜底 ——
        // 无登录态且表不在 strict-tables 清单时拦截器会放行不补列，
        // 群成员就会落进默认租户，该租户用户随后按真实租户查不到自己刚建的群。
        owner.setTenantId(TenantHelper.getTenantIdOrDefault());
        memberRepository.save(owner);

        // 添加其他成员
        if (memberIds != null && !memberIds.trim().isEmpty()) {
            String[] ids = memberIds.split(",");
            List<Long> joinIds = new ArrayList<>();
            for (String memberId : ids) {
                // 入参是逗号分隔的 ID 串，这里一次性解析成 Long；
                // 解析失败（空串、非数字）返回 null 直接跳过，避免脏 ID 落库时再抛异常。
                Long memberUserId = parseUserId(memberId);
                if (memberUserId != null && !memberUserId.equals(currentUserId)) {
                    joinIds.add(memberUserId);
                }
            }
            Map<Long, String> displayNames = queryDisplayNames(joinIds);
            for (Long memberUserId : joinIds) {
                ImGroupMember member = ImGroupMember.join(
                    groupId,
                    memberUserId,
                    displayNames.getOrDefault(memberUserId, "用户" + memberUserId),
                    null,
                    GroupPosition.MEMBER
                );
                member.setId(UUID.randomUUID().toString().replace("-", ""));
                member.setCreateTime(LocalDateTime.now());
                member.setTenantId(TenantHelper.getTenantIdOrDefault());
                memberRepository.save(member);
            }
        }

        // 预热成员缓存（创建后立刻可供推送/未读使用）
        Set<String> allMemberIds = groupRepository.findMembersByGroupId(groupId).stream()
                .map(m -> ImGroupMember.toUserIdText(m.getUserId()))
                .filter(id -> id != null && !id.isBlank())
                .collect(Collectors.toSet());
        groupMemberCacheService.cacheGroupMembers(groupId, allMemberIds);

        // G2-42：同步本机 SSE 群成员缓存 + 集群广播
        syncSseGroupMembers(groupId);

        // 建群审计
        auditLogService.logGroupOperation(groupId, "GROUP_CREATE", String.valueOf(currentUserId),
                getCurrentUsername(), null, null, groupName);

        return groupId;
    }

    @Override
    public GroupDTO getGroupInfo(String groupId) {
        assertCurrentUserIsMember(groupId);
        return groupRepository.findById(groupId).map(this::toGroupDTO).orElse(null);
    }

    @Override
    public List<GroupDTO.GroupMemberDTO> getGroupMembers(String groupId) {
        assertCurrentUserIsMember(groupId);
        // P1-8优化：优先从缓存获取群成员
        Set<String> cachedMemberIds = groupMemberCacheService.getGroupMembers(groupId);
        if (cachedMemberIds != null && !cachedMemberIds.isEmpty()) {
            // 缓存命中，从数据库获取完整信息（避免缓存整个DTO）
            List<ImGroupMember> members = groupRepository.findMembersByGroupId(groupId);
            // 更新缓存
            Set<String> currentMemberIds = members.stream()
                .map(m -> ImGroupMember.toUserIdText(m.getUserId()))
                .filter(id -> id != null && !id.isBlank())
                .collect(Collectors.toSet());
            groupMemberCacheService.cacheGroupMembers(groupId, currentMemberIds);
            return toGroupMemberDTOList(members);
        }

        // 缓存未命中，查询数据库并缓存
        List<ImGroupMember> members = groupRepository.findMembersByGroupId(groupId);
        Set<String> memberIds = members.stream()
            .map(m -> ImGroupMember.toUserIdText(m.getUserId()))
            .filter(id -> id != null && !id.isBlank())
            .collect(Collectors.toSet());
        groupMemberCacheService.cacheGroupMembers(groupId, memberIds);

        return toGroupMemberDTOList(members);
    }

    @Override
    public List<String> resolveMemberIds(String groupId) {
        if (groupId == null || groupId.isBlank()) {
            return List.of();
        }
        Set<String> cached = groupMemberCacheService.getGroupMembers(groupId);
        if (cached != null && !cached.isEmpty()) {
            return List.copyOf(cached);
        }
        List<ImGroupMember> members = groupRepository.findMembersByGroupId(groupId);
        Set<String> ids = members.stream()
                // 成员 ID 内部口径为 Long，缓存/下游契约仍是字符串集合，统一走 toUserIdText 出口。
                .map(m -> ImGroupMember.toUserIdText(m.getUserId()))
                .filter(id -> id != null && !id.isBlank())
                .collect(Collectors.toSet());
        if (!ids.isEmpty()) {
            groupMemberCacheService.cacheGroupMembers(groupId, ids);
        }
        return List.copyOf(ids);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateGroup(String groupId, String name, String avatar) {
        assertCurrentUserIsOwnerOrAdmin(groupId);
        groupRepository.findById(groupId).ifPresent(group -> {
            Map<String, Object> changes = new HashMap<>();
            if (name != null && !name.trim().isEmpty()) {
                group.updateName(name);
                changes.put("name", name);
            }
            if (avatar != null && !avatar.trim().isEmpty()) {
                group.updateAvatar(avatar);
                changes.put("avatar", avatar);
            }
            groupRepository.save(group);
            log.info("[Group] 群信息已更新: groupId={}, name={}, avatar={}", groupId, name, avatar);
            
            if (!changes.isEmpty()) {
                notificationService.notifyGroupUpdate(groupId, "info", changes);
                // 群信息变更审计（只记被修改的字段名，不落头像地址等长内容）
                auditLogService.logGroupOperation(groupId, "GROUP_UPDATE",
                        String.valueOf(getCurrentUserId()), getCurrentUsername(),
                        null, null, String.join(",", changes.keySet()));
            }
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int appendGroupUser(String groupId, String addIds, String addIdNames) {
        assertCurrentUserIsOwnerOrAdmin(groupId);
        if (addIds == null || addIds.trim().isEmpty()) {
            return -1;
        }

        String[] ids = addIds.split(",");
        String[] names = (addIdNames != null && !addIdNames.trim().isEmpty())
            ? addIdNames.split(",")
            : new String[ids.length];
        // 调用方没带名字时用 sys_user 的真实展示名兜底，而不是落一串雪花 ID 的占位名
        List<Long> parsedIds = new ArrayList<>();
        for (String id : ids) {
            Long parsed = parseUserId(id);
            if (parsed != null) {
                parsedIds.add(parsed);
            }
        }
        Map<Long, String> displayNames = queryDisplayNames(parsedIds);

        for (int i = 0; i < ids.length; i++) {
            String memberId = ids[i].trim();
            // user_id 列是 bigint，先解析再走后续判断——
            // 非法 ID（空串 / 非数字）直接跳过，省掉一次注定为假的 exists 查询。
            Long memberUserId = parseUserId(memberId);
            if (memberUserId == null) {
                log.warn("[Group] 成员 ID 非法，跳过: groupId={}, memberId={}", groupId, memberId);
                continue;
            }

            // 检查是否已存在
            if (memberRepository.existsInGroup(groupId, memberId)) {
                log.warn("[Group] 成员已存在: groupId={}, userId={}", groupId, memberId);
                continue;
            }

            String memberName = displayNames.get(memberUserId);
            if (memberName == null && i < names.length && names[i] != null && !names[i].isBlank()) {
                memberName = names[i].trim();
            }
            if (memberName == null) {
                memberName = "用户" + memberId;
            }

            ImGroupMember member = ImGroupMember.join(
                groupId,
                memberUserId,
                memberName,
                null,
                GroupPosition.MEMBER
            );
            member.setId(UUID.randomUUID().toString().replace("-", ""));
            member.setCreateTime(LocalDateTime.now());
            member.setTenantId(TenantHelper.getTenantIdOrDefault());
            memberRepository.save(member);
            log.info("[Group] 成员已添加: groupId={}, userId={}, userName={}", groupId, memberId, memberName);
            
            // P1-8优化：失效群成员缓存
            groupMemberCacheService.invalidateGroupMembers(groupId);
            
            // WebSocket通知
            Map<String, Object> data = new HashMap<>();
            data.put("userId", memberId);
            data.put("userName", memberName);
            notificationService.notifyGroupUpdate(groupId, "memberAdded", data);
        }

        // G2-42：新增成员后全量同步本机 SSE 缓存 + 集群广播
        syncSseGroupMembers(groupId);

        // 加人审计（多目标统一放 content，避免超出 to_user_id 长度）
        auditLogService.logGroupOperation(groupId, "GROUP_MEMBER_ADD",
                String.valueOf(getCurrentUserId()), getCurrentUsername(), null, null,
                "userIds=" + addIds);

        return 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deleteGroupUser(String groupId, String userId) {
        assertCurrentUserIsOwnerOrAdmin(groupId);
        if (userId == null || userId.trim().isEmpty()) {
            return -1;
        }

        // 检查是否是群主
        ImGroup group = groupRepository.findById(groupId).orElse(null);
        if (group != null && group.isOwner(userId)) {
            log.warn("[Group] 不能移除群主: groupId={}, userId={}", groupId, userId);
            return -2;
        }

        // 删除成员
        Optional<ImGroupMember> memberOpt = memberRepository.findByGroupIdAndUserId(groupId, userId);
        String userName = memberOpt.map(ImGroupMember::getUserName).orElse(userId);
        
        groupRepository.removeMember(groupId, userId);
        log.info("[Group] 成员已移除: groupId={}, userId={}", groupId, userId);
        
        // P1-8优化：失效群成员缓存
        groupMemberCacheService.invalidateGroupMembers(groupId);
        
// WebSocket通知
        Map<String, Object> data = new HashMap<>();
        data.put("userId", userId);
        data.put("userName", userName);
        notificationService.notifyGroupUpdate(groupId, "memberRemoved", data);

        // G2-42：移除成员后全量同步本机 SSE 缓存 + 集群广播（退群/被踢用户立即摘除白名单）
        syncSseGroupMembers(groupId);

        // 踢人审计（单目标记到 toUser，便于按人追溯）
        auditLogService.logGroupOperation(groupId, "GROUP_MEMBER_REMOVE",
                String.valueOf(getCurrentUserId()), getCurrentUsername(), userId, userName, null);

        return 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void setGroupRole(String groupId, String userIds, String position) {
        assertCurrentUserIsOwner(groupId);
        // 3-成员）
        if (userIds == null || userIds.trim().isEmpty()) {
            return;
        }

        GroupPosition targetPosition = GroupPosition.fromCode(position);
        // 群主必须唯一，只能走 transferOwner 转让，禁止这里直接设群主，
        // 否则会出现多个 position=1 的成员、且 im_group.create_user 与实际群主不一致。
        if (targetPosition == GroupPosition.OWNER) {
            throw new IllegalArgumentException("请使用群主转让功能变更群主");
        }

        ImGroup group = groupRepository.findById(groupId)
                .orElseThrow(() -> new IllegalArgumentException("群不存在"));
        String[] ids = userIds.split(",");

        for (String userId : ids) {
            String trimmedId = userId.trim();
            if (trimmedId.isEmpty()) continue;

            // 群主的角色不允许通过普通角色接口修改，必须先转让群主
            if (group.isOwner(trimmedId)) {
                throw new IllegalArgumentException("不能修改群主角色，请先转让群主");
            }

            Optional<ImGroupMember> memberOpt = memberRepository.findByGroupIdAndUserId(groupId, trimmedId);
            memberOpt.ifPresent(member -> {
                member.setPosition(targetPosition);
                memberRepository.update(member);
                log.info("[Group] 角色已设置: groupId={}, userId={}, position={}", groupId, trimmedId, position);
            });
        }
        // 角色变更会影响 @所有人、禁言等权限判定，同步失效成员缓存
        groupMemberCacheService.invalidateGroupMembers(groupId);
        syncSseGroupMembers(groupId);

        // 角色变更审计
        auditLogService.logGroupOperation(groupId, "GROUP_ROLE_SET",
                String.valueOf(getCurrentUserId()), getCurrentUsername(), null, null,
                "userIds=" + userIds + ",position=" + position);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void transferOwner(String groupId, String newOwnerId) {
        // 仅当前群主可转让，且必须是群成员，转让后保证群主唯一
        assertCurrentUserIsOwner(groupId);

        if (newOwnerId == null || newOwnerId.isBlank()) {
            throw new IllegalArgumentException("新群主不能为空");
        }
        String targetId = newOwnerId.trim();
        Long currentUserId = getCurrentUserId();
        if (currentUserId == null) {
            throw new IllegalStateException("用户未登录");
        }
        String currentId = String.valueOf(currentUserId);
        if (currentId.equals(targetId)) {
            throw new IllegalArgumentException("新群主不能是当前群主");
        }

        ImGroup group = groupRepository.findById(groupId)
                .orElseThrow(() -> new IllegalArgumentException("群不存在"));

        ImGroupMember newOwner = memberRepository.findByGroupIdAndUserId(groupId, targetId)
                .orElseThrow(() -> new IllegalArgumentException("新群主不是群成员"));
        ImGroupMember oldOwner = memberRepository.findByGroupIdAndUserId(groupId, currentId).orElse(null);

        // 先授予新群主，再降级原群主，避免中途出现“没有群主”的窗口（同一事务内原子生效）
        newOwner.setPosition(GroupPosition.OWNER);
        memberRepository.update(newOwner);
        if (oldOwner != null) {
            oldOwner.setPosition(GroupPosition.MEMBER);
            memberRepository.update(oldOwner);
        }

        // 群主身份以 im_group.create_user 为准，必须与成员角色同时更新
        group.setCreateUser(targetId);
        String newOwnerName = newOwner.getUserName();
        if (newOwnerName != null && !newOwnerName.isBlank()) {
            group.setCreateUserName(newOwnerName);
        }
        groupRepository.save(group);

        groupMemberCacheService.invalidateGroupMembers(groupId);
        syncSseGroupMembers(groupId);

        Map<String, Object> data = new HashMap<>();
        data.put("newOwnerId", targetId);
        data.put("oldOwnerId", currentId);
        notificationService.notifyGroupUpdate(groupId, "ownerTransferred", data);
        // 群主转让审计（新旧群主都要可追溯）
        auditLogService.logGroupOperation(groupId, "GROUP_OWNER_TRANSFER",
                currentId, getCurrentUsername(), targetId, newOwnerName,
                "oldOwnerId=" + currentId);
        log.info("[Group] 群主已转让: groupId={}, oldOwnerId={}, newOwnerId={}", groupId, currentId, targetId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void setAllMuted(String groupId, boolean allMuted) {
        // 全员禁言是群级强管控，仅群主可开关（管理员可以单人禁言）
        assertCurrentUserIsOwner(groupId);

        ImGroup group = groupRepository.findById(groupId)
                .orElseThrow(() -> new IllegalArgumentException("群不存在"));
        if (group.isAllMuted() == allMuted) {
            // 幂等：状态一致时直接返回，避免无意义的写库与推送
            return;
        }
        group.setAllMuted(allMuted);
        groupRepository.save(group);

        Map<String, Object> data = new HashMap<>();
        data.put("allMuted", allMuted);
        notificationService.notifyGroupUpdate(groupId, "allMutedChanged", data);
        // 全员禁言开关审计
        auditLogService.logGroupOperation(groupId, "GROUP_ALL_MUTE",
                String.valueOf(getCurrentUserId()), getCurrentUsername(), null, null,
                "allMuted=" + allMuted);
        log.info("[Group] 全员禁言状态已更新: groupId={}, allMuted={}", groupId, allMuted);
    }

    @Override
    public List<GroupDTO> getMyGroups() {
        Long userId = getCurrentUserId();
        if (userId == null) {
            return List.of();
        }

        // 查询用户作为成员加入的群
        List<ImGroup> memberGroups = groupRepository.findByMember(String.valueOf(userId));
        // 也查询用户创建的群
        List<ImGroup> createdGroups = groupRepository.findByOwnerId(userId);

        // 合并去重（用户可能既是创建者也是成员）
        java.util.Set<String> seenIds = new java.util.HashSet<>();
        List<GroupDTO> result = new java.util.ArrayList<>();
        for (ImGroup g : memberGroups) {
            if (seenIds.add(g.getGroupId())) {
                result.add(toGroupDTO(g));
            }
        }
        for (ImGroup g : createdGroups) {
            if (seenIds.add(g.getGroupId())) {
                result.add(toGroupDTO(g));
            }
        }
        return result;
    }

    @Override
    public List<GroupDTO.GroupMemberDTO> getAddGroupUserList() {
        // 此处返回空是有意为之，不是未完成的坑，审计时曾被误判为缺陷。
        //   依据一：前端生产代码（views/wecom 建群流程）选人走 /admin/userselector/* 通讯录，
        //         压根不调用 /fe/im/group/createCandidate；
        //   依据二：本接口在 API 层有封装（im-social.ts 的 getGroupCreateCandidates）但无任何组件调用，
        //         仅被未被挂载的孤儿组件引用。
        // 因此不实现"从通讯录再查一遍"的重复逻辑——那是无调用方的冗余功能。
        return List.of();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void muteMember(String groupId, String userId, boolean mute) {
        assertCurrentUserIsOwnerOrAdmin(groupId);
        LocalDateTime muteEndTime = mute ? LocalDateTime.now().plusYears(10) : null;
        memberRepository.updateMuteStatus(groupId, userId, muteEndTime);
        // 单人禁言审计
        auditLogService.logGroupOperation(groupId, mute ? "GROUP_MEMBER_MUTE" : "GROUP_MEMBER_UNMUTE",
                String.valueOf(getCurrentUserId()), getCurrentUsername(), userId, null, null);
        log.info("[Group] 禁言状态已更新: groupId={}, userId={}, mute={}", groupId, userId, mute);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void disbandGroup(String groupId) {
        assertCurrentUserIsOwner(groupId);
        groupRepository.disband(groupId);
        groupMemberCacheService.invalidateGroupMembers(groupId);
        // G2-42：解散后清空本机 SSE 缓存 + 集群广播空白名单
        clearSseGroupMembers(groupId);
        // 解散审计
        auditLogService.logGroupOperation(groupId, "GROUP_DISBAND",
                String.valueOf(getCurrentUserId()), getCurrentUsername(), null, null, null);
        log.info("[Group] 群已解散: groupId={}", groupId);
    }

    @Override
    public GroupDTO getGroupById(String groupId, Long userId) {
        return groupRepository.findById(groupId).map(this::toGroupDTO).orElse(null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteGroup(String groupId, Long userId) {
        ImGroup group = groupRepository.findById(groupId).orElse(null);
        if (group == null) {
            throw new IllegalArgumentException("群不存在");
        }
        if (!group.isOwner(String.valueOf(userId))) {
            throw new IllegalArgumentException("只有群主可以解散群");
        }
        groupRepository.disband(groupId);
        groupMemberCacheService.invalidateGroupMembers(groupId);
        // G2-42：解散后清空本机 SSE 缓存 + 集群广播空白名单
        clearSseGroupMembers(groupId);
        // 解散审计
        auditLogService.logGroupOperation(groupId, "GROUP_DISBAND",
                String.valueOf(userId), getCurrentUsername(), null, null, null);
        log.info("[Group] 群已删除: groupId={}, userId={}", groupId, userId);
    }

    @Override
    public List<GroupDTO.GroupMemberDTO> getAppendGroupUser(String groupId) {
        // 与 getAddGroupUserList 同理，返回空是有意为之而非缺陷。
        //   群成员选择统一走 /admin/userselector/* 通讯录，本接口无生产调用方，
        //   仅为兼容未被挂载的孤儿组件而保留。
        return List.of();
    }

    // ========== 私有方法 ==========

    private void assertCurrentUserIsMember(String groupId) {
        Long uid = getCurrentUserId();
        if (uid == null) {
            throw new IllegalStateException("用户未登录");
        }
        if (!groupRepository.isMember(groupId, String.valueOf(uid))) {
            throw new IllegalArgumentException("您不是该群成员");
        }
    }

    private void assertCurrentUserIsOwner(String groupId) {
        Long uid = getCurrentUserId();
        if (uid == null) {
            throw new IllegalStateException("用户未登录");
        }
        ImGroup group = groupRepository.findById(groupId)
                .orElseThrow(() -> new IllegalArgumentException("群不存在"));
        if (!group.isOwner(String.valueOf(uid))) {
            throw new IllegalArgumentException("仅群主可操作");
        }
    }

    private void assertCurrentUserIsOwnerOrAdmin(String groupId) {
        Long uid = getCurrentUserId();
        if (uid == null) {
            throw new IllegalStateException("用户未登录");
        }
        String userId = String.valueOf(uid);
        ImGroup group = groupRepository.findById(groupId)
                .orElseThrow(() -> new IllegalArgumentException("群不存在"));
        if (group.isOwner(userId)) {
            return;
        }
        Optional<ImGroupMember> member = memberRepository.findByGroupIdAndUserId(groupId, userId);
        if (member.isEmpty() || member.get().getPosition() != GroupPosition.ADMIN) {
            throw new IllegalArgumentException("仅群主或管理员可操作");
        }
    }

    private Long getCurrentUserId() {
        try {
            return securityUtil.getCurrentUserId();
        } catch (Exception e) {
            log.warn("[Group] 获取当前用户失败: {}", e.getMessage());
            return null;
        }
    }

    private String getCurrentUsername() {
        try {
            return securityUtil.getCurrentUsername();
        } catch (Exception e) {
            return "匿名用户";
        }
    }

    private String getTenantId() {
        try {
            // 从 LoginHelper 获取租户ID
            return org.flowengine.common.satoken.utils.LoginHelper.getTenantId();
        } catch (Exception e) {
            return "000000"; // 默认租户
        }
    }

    /**
     * 把外部传入的用户 ID 文本解析成领域口径的 Long。
     * im_group_member.user_id 是 bigint，成员 ID 以逗号分隔串进来的
     * （建群、加群成员）必须先解析再落库，否则 MyBatis-Plus 会用 StringTypeHandler 走 setString，
     * PostgreSQL 直接报 SQLState 42804（varchar 表达式赋给 bigint，无隐式 cast）→ 接口 500。
     * 与仓储层 parseLong 同口径：空串 / 非数字返回 null，调用方据此跳过脏 ID，避免注定失败的 SQL。
     */
    private Long parseUserId(String value) {
        if (value == null) {
            return null;
        }
        String text = value.trim();
        if (text.isEmpty()) {
            return null;
        }
        try {
            return Long.valueOf(text);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private GroupDTO toGroupDTO(ImGroup g) {
        // 改为 builder，补出群应用与群文件夹字段，
        // 前端群信息面板据此渲染「新建群时选择的应用」，不再使用占位应用。
        return GroupDTO.builder()
            .groupId(g.getGroupId())
            .groupName(g.getGroupName())
            .groupAvatar(g.getGroupAvatar())
            .groupNum(g.getGroupNum())
            .createUser(g.getCreateUser())
            .createTime(g.getCreateTime())
            .groupStatus(g.isGroupDeleted() ? "deleted" : null)
            .start(g.isEnabled())
            .appListJson(g.getAppListJson())
            .apps(g.getApps())
            .folderId(g.getFolderId())
            .folderName(g.getFolderName())
            .allMuted(g.isAllMuted())
            .members(null)
            .build();
    }

    // ========== G2-42：SSE 群成员缓存同步 ==========

    /**
     * G2-42 新增：群成员变更后，查询最新全量成员，同步本机 SSE 缓存并广播集群。
     * <p>
     * 目标：退群/被移除成员立即从 SSE 群广播白名单摘除（防越权收包），
     * 新加入成员立即纳入；多实例经 ImClusterPushBridge 广播收敛。
     */
    private void syncSseGroupMembers(String groupId) {
        if (groupId == null || groupId.isBlank()) return;
        try {
            List<String> memberIds = groupRepository.findMembersByGroupId(groupId).stream()
                    // SSE 白名单与集群广播按字符串用户 ID 传输，这里统一转换口径。
                    .map(m -> ImGroupMember.toUserIdText(m.getUserId()))
                    .filter(id -> id != null && !id.isBlank())
                    .distinct()
                    .collect(Collectors.toList());
            sseService.syncGroupMembers(groupId, memberIds);
            clusterPushBridge.publishGroupMembersSync(groupId, memberIds);
        } catch (Exception e) {
            log.warn("[Group] SSE 群成员同步失败: groupId={}, err={}", groupId, e.getMessage());
        }
    }

    /**
     * G2-42 新增：群解散时清空本机 SSE 缓存并向集群广播空白名单。
     */
    private void clearSseGroupMembers(String groupId) {
        if (groupId == null || groupId.isBlank()) return;
        try {
            sseService.syncGroupMembers(groupId, List.of());
            clusterPushBridge.publishGroupMembersSync(groupId, List.of());
        } catch (Exception e) {
            log.warn("[Group] SSE 群成员清理失败: groupId={}, err={}", groupId, e.getMessage());
        }
    }

    /**
     * 成员列表的展示名以 sys_user 现取为准 —— im_group_member.user_name 只是入群时的快照，
     * 用户改昵称后不会回写，历史数据里还有一批 "用户+雪花ID" 的占位名。这里读取时覆盖，不改写数据库。
     */
    private List<GroupDTO.GroupMemberDTO> toGroupMemberDTOList(List<ImGroupMember> members) {
        if (members.isEmpty()) {
            return new ArrayList<>();
        }
        List<Long> userIds = members.stream()
            .map(ImGroupMember::getUserId)
            .filter(java.util.Objects::nonNull)
            .distinct()
            .toList();
        Map<Long, String> displayNames = queryDisplayNames(userIds);
        List<GroupDTO.GroupMemberDTO> result = new ArrayList<>(members.size());
        for (ImGroupMember m : members) {
            GroupDTO.GroupMemberDTO dto = toGroupMemberDTO(m);
            String fresh = m.getUserId() == null ? null : displayNames.get(m.getUserId());
            if (fresh != null && !fresh.isBlank()) {
                dto.setUserName(fresh);
            }
            result.add(dto);
        }
        return result;
    }

    /**
     * 批量取 sys_user 的展示名：nick_name 优先、user_name 兜底。
     * 不在 sys_user 里的 ID（外部 IM 用户）不会出现在结果中，由调用方决定回落口径。
     */
    private Map<Long, String> queryDisplayNames(Collection<Long> userIds) {
        Map<Long, String> displayNames = new HashMap<>();
        if (userIds == null || userIds.isEmpty()) {
            return displayNames;
        }
        String placeholders = userIds.stream().map(id -> "?").collect(Collectors.joining(","));
        String sql = "SELECT user_id, nick_name, user_name FROM sys_user WHERE user_id IN (" + placeholders + ") AND del_flag = '0'";
        try {
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql, userIds.toArray());
            for (Map<String, Object> row : rows) {
                if (row.get("user_id") == null) {
                    continue;
                }
                Long uid = ((Number) row.get("user_id")).longValue();
                String nickName = row.get("nick_name") != null ? String.valueOf(row.get("nick_name")) : null;
                String loginName = row.get("user_name") != null ? String.valueOf(row.get("user_name")) : null;
                String displayName = (nickName != null && !nickName.isBlank()) ? nickName : loginName;
                if (displayName != null && !displayName.isBlank()) {
                    displayNames.put(uid, displayName);
                }
            }
        } catch (Exception e) {
            log.warn("[Group] 批量查询用户展示名失败: {}", e.getMessage());
        }
        return displayNames;
    }

    private GroupDTO.GroupMemberDTO toGroupMemberDTO(ImGroupMember m) {
        return new GroupDTO.GroupMemberDTO(
            m.getGroupId(),
            // GroupMemberDTO.userId 对外是字符串（前端 JSON 精度考虑），领域侧 Long 在此收口。
            ImGroupMember.toUserIdText(m.getUserId()),
            m.getUserName(),
            m.getAvatar(),
            m.getPosition() != null ? m.getPosition().code() : "3",
            m.isEstoppel()
        );
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void leaveGroup(String groupId) {
        Long currentUserId = getCurrentUserId();
        if (currentUserId == null) {
            throw new IllegalStateException("用户未登录");
        }

        Optional<ImGroupMember> memberOpt = memberRepository.findByGroupIdAndUserId(groupId, String.valueOf(currentUserId));
        ImGroupMember member = memberOpt.orElse(null);
        if (member == null) {
            throw new IllegalArgumentException("您不在该群中");
        }

        if (GroupPosition.OWNER.equals(member.getPosition())) {
            throw new IllegalArgumentException("群主不能退出群聊，请先转让群主或解散群");
        }

        memberRepository.quitGroup(groupId, String.valueOf(currentUserId));
        groupMemberCacheService.invalidateGroupMembers(groupId);
        // G2-42：退群后全量同步本机 SSE 缓存 + 集群广播
        syncSseGroupMembers(groupId);
        // 退群审计
        auditLogService.logGroupOperation(groupId, "GROUP_LEAVE",
                String.valueOf(currentUserId), getCurrentUsername(), null, null, null);
        log.info("[Group] 用户退出群聊: groupId={}, userId={}", groupId, currentUserId);
    }

    /**
     * @所有人权限——群主或管理员。
     * 与 assertCurrentUserIsOwnerOrAdmin 同口径，差别只在操作者 ID 由调用方显式传入。
     */
    @Override
    public boolean canMentionAll(String groupId, String userId) {
        if (groupId == null || groupId.isBlank() || userId == null || userId.isBlank()) {
            return false;
        }
        ImGroup group = groupRepository.findById(groupId).orElse(null);
        if (group == null) {
            return false;
        }
        if (group.isOwner(userId)) {
            return true;
        }
        return memberRepository.findByGroupIdAndUserId(groupId, userId)
                .map(member -> member.getPosition() == GroupPosition.ADMIN)
                .orElse(false);
    }

    // ========== 群邀请链接 / 二维码（20261206-chenweihua） ==========

    /** 邀请链接默认有效期（天）：够短能自动失效，够长便于线下分享 */
    private static final int INVITE_VALID_DAYS = 7;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public GroupInviteDTO createGroupInvite(String groupId) {
        // 邀请链接等价于入群凭证，只允许能代表群的人生成
        assertCurrentUserIsOwnerOrAdmin(groupId);
        ImGroup group = groupRepository.findById(groupId)
                .orElseThrow(() -> new IllegalArgumentException("群不存在"));
        if (!group.isActive()) {
            throw new IllegalArgumentException("群已解散");
        }

        // 已有可用邀请就复用：群主反复打开二维码拿到同一个链接，
        // 先前分享出去的图片不会因为再点一次就失效。
        ImGroupInvite invite = inviteRepository.findActiveByGroupId(groupId).orElseGet(() -> {
            ImGroupInvite created = new ImGroupInvite();
            created.setId(UUID.randomUUID().toString().replace("-", ""));
            created.setGroupId(groupId);
            // token 用无横线 UUID，32 位十六进制：不可枚举，且长度适配 varchar(64)
            created.setToken(UUID.randomUUID().toString().replace("-", ""));
            created.setInviterId(getCurrentUserId());
            created.setInviterName(getCurrentUsername());
            // 0 = 不限次数，失效只由过期时间控制，避免大群分享时人数被卡住
            created.setMaxUses(0);
            created.setUsedCount(0);
            created.setExpireTime(LocalDateTime.now().plusDays(INVITE_VALID_DAYS));
            created.setCreateTime(LocalDateTime.now());
            created.setTenantId(TenantHelper.getTenantIdOrDefault());
            return inviteRepository.save(created);
        });
        return toGroupInviteDTO(invite, group);
    }

    @Override
    public GroupInviteDTO getGroupInviteInfo(String token) {
        ImGroupInvite invite = requireUsableInvite(token);
        ImGroup group = requireActiveGroup(invite.getGroupId());
        return toGroupInviteDTO(invite, group);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public GroupInviteDTO joinGroupByInvite(String token) {
        Long currentUserId = getCurrentUserId();
        if (currentUserId == null) {
            throw new IllegalStateException("用户未登录");
        }
        ImGroupInvite invite = requireUsableInvite(token);
        String groupId = invite.getGroupId();
        ImGroup group = requireActiveGroup(groupId);
        String uid = String.valueOf(currentUserId);

        // 幂等：已在群里直接返回，不重复占用使用次数、不重复写成员行
        if (groupRepository.isMember(groupId, uid)) {
            return toGroupInviteDTO(invite, group);
        }
        // 先占用一次使用次数（并发下靠这条带条件的 UPDATE 防超发），
        // 失败说明链接刚被用尽，直接拒绝，后面的成员写入随事务一起不落库。
        if (inviteRepository.increaseUsedCount(invite.getId()) == 0) {
            throw new IllegalArgumentException("邀请链接已达使用上限");
        }

        // 展示名取 sys_user 现名，取不到再退回登录名，避免落「用户+ID」占位名
        String userName = queryDisplayNames(List.of(currentUserId)).get(currentUserId);
        if (userName == null || userName.isBlank()) {
            userName = getCurrentUsername();
        }
        ImGroupMember member = ImGroupMember.join(groupId, currentUserId, userName, null, GroupPosition.MEMBER);
        member.setId(UUID.randomUUID().toString().replace("-", ""));
        member.setCreateTime(LocalDateTime.now());
        member.setTenantId(TenantHelper.getTenantIdOrDefault());
        memberRepository.save(member);

        // 与加人接口同口径：失效成员缓存、同步 SSE 白名单、推送成员变更
        groupMemberCacheService.invalidateGroupMembers(groupId);
        syncSseGroupMembers(groupId);
        Map<String, Object> data = new HashMap<>();
        data.put("userId", uid);
        data.put("userName", userName);
        notificationService.notifyGroupUpdate(groupId, "memberAdded", data);
        auditLogService.logGroupOperation(groupId, "GROUP_INVITE_JOIN", uid, userName, null, null, "via=invite");
        log.info("[Group] 凭邀请入群: groupId={}, userId={}", groupId, uid);

        return toGroupInviteDTO(invite, group);
    }

    /**
     * 校验邀请令牌是否可用：存在、未过期、未用尽。
     * 三种失败用不同文案，前端可直接提示用户是「无效」还是「过期」。
     */
    private ImGroupInvite requireUsableInvite(String token) {
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("邀请链接无效");
        }
        ImGroupInvite invite = inviteRepository.findByToken(token)
                .orElseThrow(() -> new IllegalArgumentException("邀请链接无效或已被撤销"));
        if (invite.isExpired()) {
            throw new IllegalArgumentException("邀请链接已过期，请联系群管理员重新生成");
        }
        if (invite.isExhausted()) {
            throw new IllegalArgumentException("邀请链接已达使用上限");
        }
        return invite;
    }

    /** 邀请只对未解散的群有效（群解散后残留链接不能把人拉进死群） */
    private ImGroup requireActiveGroup(String groupId) {
        ImGroup group = groupRepository.findById(groupId)
                .orElseThrow(() -> new IllegalArgumentException("群不存在"));
        if (!group.isActive()) {
            throw new IllegalArgumentException("群已解散");
        }
        return group;
    }

    /** 邀请信息对外模型：群资料现取（改名/换头像后扫码页立即跟着变） */
    private GroupInviteDTO toGroupInviteDTO(ImGroupInvite invite, ImGroup group) {
        return GroupInviteDTO.builder()
                .token(invite.getToken())
                .groupId(group.getGroupId())
                .groupName(group.getGroupName())
                .groupAvatar(group.getGroupAvatar())
                .memberCount(memberRepository.countByGroupId(group.getGroupId()))
                .inviterName(invite.getInviterName())
                .expireTime(invite.getExpireTime())
                .maxUses(invite.getMaxUses())
                .usedCount(invite.getUsedCount())
                .build();
    }
}
