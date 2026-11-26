package org.flowengine.pm.application.support;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.pm.domain.model.config.PmConfigModel;
import org.flowengine.pm.domain.model.entity.PmMember;
import org.flowengine.pm.domain.model.entity.PmProject;
import org.flowengine.pm.domain.repository.PmMemberRepository;
import org.flowengine.pm.domain.repository.PmProjectRepository;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 项目级权限唯一入口（20261127-chenweihua）
 * <p>
 * 权限点授予项目角色而非具体人（Jira 权限方案实践）；superadmin 通配放行。
 * 可见性三档：公开全员可读 / 私有列表可见摘要内容仅成员 / 保密非成员零出现。
 * 列表与详情/写操作口径必须一致——都经本类判定。
 */
@Component
@RequiredArgsConstructor
public class PmPermissionChecker {

    private final PmProjectRepository projectRepository;
    private final PmMemberRepository memberRepository;

    public PmProject requireProject(Long projectId) {
        PmProject project = projectRepository.selectById(projectId);
        if (project == null) {
            throw new ServiceException("项目不存在或已被删除");
        }
        return project;
    }

    public boolean isSuperAdmin() {
        return LoginHelper.isSuperAdmin();
    }

    public PmMember memberOf(Long projectId) {
        Long userId = LoginHelper.getUserId();
        if (userId == null) {
            return null;
        }
        LambdaQueryWrapper<PmMember> w = new LambdaQueryWrapper<>();
        w.eq(PmMember::getProjectId, projectId).eq(PmMember::getUserId, userId);
        return memberRepository.selectList(w).stream().findFirst().orElse(null);
    }

    /** 当前用户项目角色；superadmin 视为 owner；非成员返回 null */
    public String roleOf(Long projectId) {
        if (isSuperAdmin()) {
            return "owner";
        }
        PmMember m = memberOf(projectId);
        return m == null ? null : m.getRoleCode();
    }

    public boolean hasPerm(Long projectId, String perm) {
        if (isSuperAdmin()) {
            return true;
        }
        PmMember m = memberOf(projectId);
        if (m == null) {
            return false;
        }
        PmProject p = requireProject(projectId);
        PmConfigModel config = PmConfigs.parse(p.getConfigJson());
        return config.getRoles().stream()
                .filter(r -> r.getCode().equals(m.getRoleCode()))
                .findFirst()
                .map(r -> r.getPerms() != null && (r.getPerms().contains("*") || r.getPerms().contains(perm)))
                .orElse(false);
    }

    public void require(Long projectId, String perm) {
        requireProject(projectId);
        if (!hasPerm(projectId, perm)) {
            throw new ServiceException("无权执行该操作（需要项目权限：" + perm + "）", 403);
        }
    }

    /** 详情/内容级浏览校验：公开放行；私有/保密须成员 */
    public void requireView(Long projectId) {
        PmProject p = requireProject(projectId);
        if (isSuperAdmin() || "public".equals(p.getVisibility())) {
            return;
        }
        if (memberOf(projectId) == null) {
            throw new ServiceException("无权访问该项目", 403);
        }
    }

    /** 列表可见性过滤：superadmin 全量；否则 公开 OR 我参与的项目（保密项目非成员零出现） */
    public void applyListVisibility(LambdaQueryWrapper<PmProject> wrapper) {
        if (isSuperAdmin()) {
            return;
        }
        Long userId = LoginHelper.getUserId();
        LambdaQueryWrapper<PmMember> mw = new LambdaQueryWrapper<>();
        mw.eq(PmMember::getUserId, userId);
        List<Long> myProjectIds = memberRepository.selectList(mw).stream().map(PmMember::getProjectId).toList();
        wrapper.and(w -> {
            w.eq(PmProject::getVisibility, "public");
            if (!myProjectIds.isEmpty()) {
                w.or().in(PmProject::getId, myProjectIds);
            }
        });
    }

    /** 归档项目只读冻结：写操作前调用 */
    public void requireWritable(Long projectId) {
        PmProject p = requireProject(projectId);
        if ("archived".equals(p.getStatus())) {
            throw new ServiceException("项目已归档，只读不可修改");
        }
    }
}