package org.flowengine.pm.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.service.UserService;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.pm.application.support.PmActivityRecorder;
import org.flowengine.pm.application.support.PmConfigs;
import org.flowengine.pm.application.support.PmNoticeSender;
import org.flowengine.pm.application.support.PmPermissionChecker;
import org.flowengine.pm.domain.model.config.PmConfigModel;
import org.flowengine.pm.domain.model.entity.PmMember;
import org.flowengine.pm.domain.model.entity.PmProject;
import org.flowengine.pm.domain.repository.PmMemberRepository;
import org.flowengine.pm.domain.repository.PmProjectRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 项目成员应用服务（20261127-chenweihua，契约 05 §4）
 * <p>
 * 批量加入重复跳过并回报；负责人（owner）禁移除禁降级——项目必须有且仅有一个负责人。
 * 移除后权限即时失效：PmPermissionChecker 按成员表实时判定，无需额外清理。
 */
@Service
@RequiredArgsConstructor
public class PmMemberApplicationService {

    private final PmMemberRepository memberRepository;
    private final PmProjectRepository projectRepository;
    private final PmPermissionChecker permission;
    private final PmActivityRecorder activityRecorder;
    private final PmNoticeSender noticeSender;
    private final UserService userService;

    public List<PmMember> list(Long projectId) {
        permission.requireView(projectId);
        LambdaQueryWrapper<PmMember> w = new LambdaQueryWrapper<>();
        w.eq(PmMember::getProjectId, projectId).orderByAsc(PmMember::getCreateTime);
        return memberRepository.selectList(w);
    }

    /** 项目角色方案来自 config_json.roles（建项时锁定的模板实例），不另建角色表 */
    public List<PmConfigModel.Role> roles(Long projectId) {
        permission.requireView(projectId);
        PmProject p = permission.requireProject(projectId);
        return PmConfigs.parse(p.getConfigJson()).getRoles();
    }

    /** 批量加入：重复成员/不存在用户跳过，返回摘要供前端提示 */
    @Transactional(rollbackFor = Exception.class)
    public String add(Long projectId, List<Long> userIds, String roleCode, Integer allocation) {
        permission.requireWritable(projectId);
        permission.require(projectId, "member:manage");
        if (userIds == null || userIds.isEmpty()) {
            throw new ServiceException("请选择要加入的成员");
        }
        if (StringUtils.isBlank(roleCode)) {
            throw new ServiceException("请选择项目角色");
        }
        if ("owner".equals(roleCode)) {
            throw new ServiceException("负责人角色不可批量授予，请先移交负责人");
        }
        PmProject p = permission.requireProject(projectId);
        requireRoleDefined(p, roleCode);
        int alloc = allocation == null ? 100 : allocation;
        if (alloc < 0 || alloc > 100) {
            throw new ServiceException("投入比例必须在 0–100 之间");
        }
        List<Long> distinctIds = userIds.stream().distinct().toList();
        Set<Long> existingUserIds = new HashSet<>();
        Map<Long, String> existingNames = new HashMap<>();
        for (PmMember m : memberRepository.selectByProjectId(projectId)) {
            existingUserIds.add(m.getUserId());
            existingNames.put(m.getUserId(), m.getUserName());
        }
        List<Long> newUserIds = distinctIds.stream().filter(id -> !existingUserIds.contains(id)).toList();
        // 批量取昵称，避免逐人查库
        Map<Long, String> nicks = newUserIds.isEmpty() ? Map.of() : userService.selectUserNicksByIds(newUserIds);
        List<String> skipped = new ArrayList<>();
        for (Long uid : distinctIds) {
            if (existingUserIds.contains(uid)) {
                skipped.add((existingNames.get(uid) == null ? String.valueOf(uid) : existingNames.get(uid)) + "（已是成员）");
                continue;
            }
            String nick = nicks == null ? null : nicks.get(uid);
            if (StringUtils.isBlank(nick)) {
                skipped.add(uid + "（用户不存在）");
                continue;
            }
            PmMember m = new PmMember();
            m.setProjectId(projectId);
            m.setUserId(uid);
            m.setUserName(nick);
            m.setRoleCode(roleCode);
            m.setAllocation(alloc);
            m.setJoinedAt(LocalDateTime.now());
            m.setTenantId(LoginHelper.getTenantId());
            m.setCreateBy(LoginHelper.getUserIdStr());
            m.setCreateTime(LocalDateTime.now());
            m.setDelFlag("0");
            memberRepository.insert(m);
            activityRecorder.record(projectId, "member", m.getId(), "member_add",
                    List.of(PmActivityRecorder.diff("roleCode", null, roleCode),
                            PmActivityRecorder.diff("allocation", null, alloc)));
            noticeSender.send(uid, projectId, "member_add", "已加入项目",
                    "你已被加入项目「" + p.getName() + "」，角色：" + roleCode + "，投入比例：" + alloc + "%",
                    "member", m.getId());
        }
        int added = distinctIds.size() - skipped.size();
        StringBuilder summary = new StringBuilder("成功加入 " + added + " 人");
        if (!skipped.isEmpty()) {
            summary.append("；跳过 ").append(skipped.size()).append(" 人：").append(String.join("、", skipped));
        }
        return summary.toString();
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateRole(Long id, String roleCode, Integer allocation) {
        PmMember existing = requireMember(id);
        permission.requireWritable(existing.getProjectId());
        permission.require(existing.getProjectId(), "member:manage");
        if (StringUtils.isBlank(roleCode) && allocation == null) {
            throw new ServiceException("请提供要修改的角色或投入比例");
        }
        if (StringUtils.isNotBlank(roleCode)) {
            PmProject p = permission.requireProject(existing.getProjectId());
            requireRoleDefined(p, roleCode);
            // owner 唯一且不可降级，否则项目失去负责人、权限方案出现空洞
            if ("owner".equals(existing.getRoleCode()) && !"owner".equals(roleCode)) {
                throw new ServiceException("负责人角色不可变更，请先移交负责人");
            }
            if ("owner".equals(roleCode) && !"owner".equals(existing.getRoleCode())) {
                throw new ServiceException("负责人角色不可授予，请先移交负责人");
            }
        }
        if (allocation != null && (allocation < 0 || allocation > 100)) {
            throw new ServiceException("投入比例必须在 0–100 之间");
        }
        PmMember patch = new PmMember();
        patch.setId(id);
        patch.setRoleCode(StringUtils.isBlank(roleCode) ? null : roleCode);
        patch.setAllocation(allocation);
        patch.setUpdateBy(LoginHelper.getUserIdStr());
        patch.setUpdateTime(LocalDateTime.now());
        memberRepository.updateById(patch);
        List<Map<String, Object>> diffs = activityRecorder.newDiffs();
        PmActivityRecorder.addIfChanged(diffs, "roleCode", existing.getRoleCode(),
                StringUtils.isBlank(roleCode) ? existing.getRoleCode() : roleCode);
        PmActivityRecorder.addIfChanged(diffs, "allocation", existing.getAllocation(),
                allocation == null ? existing.getAllocation() : allocation);
        activityRecorder.record(existing.getProjectId(), "member", id, "member_role_update", diffs);
    }

    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要移除的成员");
        }
        List<PmMember> members = memberRepository.selectByIds(ids);
        if (members.isEmpty()) {
            throw new ServiceException("成员不存在或已被移除");
        }
        for (PmMember m : members) {
            if ("owner".equals(m.getRoleCode())) {
                throw new ServiceException("项目负责人不可移除：" + m.getUserName());
            }
        }
        Set<Long> checked = new HashSet<>();
        for (PmMember m : members) {
            if (checked.add(m.getProjectId())) {
                permission.requireWritable(m.getProjectId());
                permission.require(m.getProjectId(), "member:manage");
            }
        }
        memberRepository.deleteByIds(ids);
        // 批量取项目名组装通知，避免逐成员查项目
        Map<Long, String> projectNames = new HashMap<>();
        for (PmProject p : projectRepository.selectByIds(new ArrayList<>(checked))) {
            projectNames.put(p.getId(), p.getName());
        }
        for (PmMember m : members) {
            activityRecorder.record(m.getProjectId(), "member", m.getId(), "member_remove",
                    List.of(PmActivityRecorder.diff("roleCode", m.getRoleCode(), null)));
            noticeSender.send(m.getUserId(), m.getProjectId(), "member_remove", "已移出项目",
                    "你已被移出项目「" + projectNames.get(m.getProjectId()) + "」，项目访问权限即时失效", "member", m.getId());
        }
    }

    private PmMember requireMember(Long id) {
        PmMember m = memberRepository.selectById(id);
        if (m == null) {
            throw new ServiceException("成员不存在或已被移除");
        }
        return m;
    }

    private void requireRoleDefined(PmProject project, String roleCode) {
        boolean defined = PmConfigs.parse(project.getConfigJson()).getRoles().stream()
                .anyMatch(r -> roleCode.equals(r.getCode()));
        if (!defined) {
            throw new ServiceException("项目角色方案中不存在该角色：" + roleCode);
        }
    }
}