package org.flowengine.pm.application.support;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.pm.domain.model.config.PmConfigModel;
import org.flowengine.pm.domain.model.entity.PmMember;
import org.flowengine.pm.domain.model.entity.PmProject;
import org.flowengine.pm.domain.repository.PmMemberRepository;
import org.flowengine.pm.domain.repository.PmProjectRepository;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 项目级权限唯一入口（
 * <p>
 * 依赖：PmProjectRepository（项目行）/ PmMemberRepository（成员行）/ PmConfigs（角色权限解析）。
 * 被依赖：全部 PM 应用服务的读写入口（78 处 permission.require*）。
 * 约束：列表、搜索、导出、报表必须走本类的可见性方法，禁止各自拼 SQL——口径漂移即越权。
 * <p>
 * 生产加固：
 * 1) 角色快照按项目缓存 60s（成员/配置变更显式 evict），把「每次判定 3 次查询 + 解析 config_json」
 *    收敛为「1 次主键查询 + 内存命中」——千项目列表页原本 3N 次 SQL，现为 N 次；
 * 2) 三档可见性拆成「列表摘要」与「内容」两套口径：私有项目非成员可在列表看到摘要行，
 *    内容仍仅成员可见；保密项目非成员零出现（此前 private 与 secret 同权，契约未落地）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PmPermissionChecker {

    /** 角色快照 TTL：权限变更为低频操作，30~60s 的陈旧窗口由 evict 兜底，避免每请求解析 JSON */
    private static final long ROLE_TTL_MS = 60_000L;
    /** 快照上限：异常流量或大量项目访问时防止无界增长（超限整体清空，退化为直查） */
    private static final int ROLE_CACHE_MAX = 5_000;

    /** role=null 表示非成员（含未登录），perms 为空集，visibility 为项目可见性 */
    private record RoleSnapshot(String role, Set<String> perms, String visibility, long expireAt) {
        boolean isMember() {
            return role != null;
        }
    }

    private final PmProjectRepository projectRepository;
    private final PmMemberRepository memberRepository;
    private final Map<Long, RoleSnapshot> roleCache = new ConcurrentHashMap<>();

    public PmProject requireProject(Long projectId) {
        if (projectId == null) {
            throw new ServiceException("项目ID不能为空");
        }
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
        return snapshot(projectId).role();
    }

    public boolean hasPerm(Long projectId, String perm) {
        return hasPerm(null, projectId, perm);
    }

    /** 重载：调用方已持有项目行时复用，省掉一次只取可见性/配置的查询 */
    public boolean hasPerm(PmProject known, Long projectId, String perm) {
        if (isSuperAdmin()) {
            return true;
        }
        Set<String> perms = snapshot(projectId, known).perms();
        return perms.contains("*") || perms.contains(perm);
    }

    public void require(Long projectId, String perm) {
        PmProject project = requireProject(projectId);
        if (!hasPerm(project, projectId, perm)) {
            throw new ServiceException("无权执行该操作（需要项目权限：" + perm + "）", 403);
        }
    }

    /** 详情/内容级浏览校验：公开全员可读；私有/保密须成员 */
    public void requireView(Long projectId) {
        PmProject p = requireProject(projectId);
        if (isSuperAdmin() || "public".equals(p.getVisibility())) {
            return;
        }
        if (!snapshot(projectId, p).isMember()) {
            throw new ServiceException("无权访问该项目", 403);
        }
    }

    /**
     * 内容可见集（列表内容、搜索、导出、报表口径）：公开 OR 我参与。
     * 私有/保密项目的内容对非成员一律不可见。
     */
    public void applyListVisibility(LambdaQueryWrapper<PmProject> wrapper) {
        if (isSuperAdmin()) {
            return;
        }
        List<Long> myProjectIds = myProjectIds();
        wrapper.and(w -> {
            w.eq(PmProject::getVisibility, "public");
            if (!myProjectIds.isEmpty()) {
                w.or().in(PmProject::getId, myProjectIds);
            }
        });
    }

    /**
     * 项目列表口径（：公开 + 私有（仅摘要） + 我参与。
     * 与内容口径的差异只体现在「私有项目对非成员显示摘要行」，保密项目仍零出现。
     * 调用方必须按 canReadContent 决定是否回填描述/成本等正文字段。
     */
    public void applySummaryVisibility(LambdaQueryWrapper<PmProject> wrapper) {
        if (isSuperAdmin()) {
            return;
        }
        List<Long> myProjectIds = myProjectIds();
        wrapper.and(w -> {
            w.in(PmProject::getVisibility, List.of("public", "private"));
            if (!myProjectIds.isEmpty()) {
                w.or().in(PmProject::getId, myProjectIds);
            }
        });
    }

    /** 列表行是否可回填正文（描述/成本/成员）：公开或成员；私有非成员只给摘要 */
    public boolean canReadContent(PmProject project) {
        if (project == null) {
            return false;
        }
        return isSuperAdmin() || "public".equals(project.getVisibility())
                || snapshot(project.getId(), project).isMember();
    }

    /** 20261206-chenweihua：按项目 ID 判断内容可见性，供跨项目只读聚合在内存里过滤 */
    public boolean canReadContent(Long projectId) {
        return projectId != null && canReadContent(liteProject(projectId));
    }

    /** 归档项目只读冻结：写操作前调用 */
    public void requireWritable(Long projectId) {
        PmProject p = requireProject(projectId);
        if ("archived".equals(p.getStatus())) {
            throw new ServiceException("项目已归档，只读不可修改");
        }
    }

    /**
     * 能力协商快照（：前端据此裁剪按钮/列/菜单，避免「全按钮可见、点击 403」。
     * 返回的 perms 已展开通配符；非成员返回空集且 contentVisible=false。
     */
    public Map<String, Object> capabilities(Long projectId) {
        PmProject p = requireProject(projectId);
        RoleSnapshot snap = snapshot(projectId, p);
        boolean superAdmin = isSuperAdmin();
        Set<String> perms = superAdmin ? new LinkedHashSet<>(List.of("*")) : snap.perms();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("projectId", String.valueOf(projectId));
        out.put("role", superAdmin ? "owner" : snap.role());
        out.put("visibility", p.getVisibility());
        out.put("status", p.getStatus());
        out.put("perms", new ArrayList<>(perms));
        out.put("contentVisible", superAdmin || "public".equals(p.getVisibility()) || snap.isMember());
        out.put("writable", !"archived".equals(p.getStatus()) && (superAdmin || snap.isMember()));
        return out;
    }

    /** 显式失效：成员增删改、配置更新、可见性变更后调用，避免 60s 陈旧窗口 */
    public void evict(Long projectId) {
        if (projectId != null) {
            roleCache.remove(projectId);
        }
    }

    // ===================== 内部 =====================

    private RoleSnapshot snapshot(Long projectId) {
        return snapshot(projectId, null);
    }

    private RoleSnapshot snapshot(Long projectId, PmProject known) {
        long now = System.currentTimeMillis();
        RoleSnapshot cached = roleCache.get(projectId);
        if (cached != null && cached.expireAt() > now) {
            return cached;
        }
        PmProject p = known != null ? known : liteProject(projectId);
        String visibility = p == null || p.getVisibility() == null ? "private" : p.getVisibility();
        String role = null;
        Set<String> perms = Set.of();
        if (isSuperAdmin()) {
            role = "owner";
            perms = Set.of("*");
        } else {
            PmMember m = memberOf(projectId);
            if (m != null) {
                role = m.getRoleCode();
                perms = rolePerms(p == null ? null : p.getConfigJson(), role);
            }
        }
        RoleSnapshot snap = new RoleSnapshot(role, perms, visibility, now + ROLE_TTL_MS);
        if (roleCache.size() > ROLE_CACHE_MAX) {
            roleCache.clear();
        }
        roleCache.put(projectId, snap);
        return snap;
    }

    /** 只取判定所需两列（可见性 + 配置），避免反序列化整行；config_json 可达数十 KB */
    private PmProject liteProject(Long projectId) {
        LambdaQueryWrapper<PmProject> w = new LambdaQueryWrapper<>();
        w.select(PmProject::getVisibility, PmProject::getConfigJson).eq(PmProject::getId, projectId);
        return projectRepository.selectList(w).stream().findFirst().orElse(null);
    }

    private Set<String> rolePerms(String configJson, String roleCode) {
        PmConfigModel config;
        try {
            config = PmConfigs.parse(configJson);
        } catch (RuntimeException e) {
            // 配置损坏时失败关闭（拒绝）而非放行：权限判定不能因脏数据升级为越权
            log.warn("[PmPerm] 项目配置解析失败，按无权限处理 role={}", roleCode, e);
            return Set.of();
        }
        if (config.getRoles() == null) {
            return Set.of();
        }
        return config.getRoles().stream()
                .filter(r -> r.getCode() != null && r.getCode().equals(roleCode))
                .findFirst()
                .map(r -> r.getPerms() == null ? Set.<String>of() : new LinkedHashSet<>(r.getPerms()))
                .orElse(Set.of());
    }

    private List<Long> myProjectIds() {
        Long userId = LoginHelper.getUserId();
        if (userId == null) {
            return List.of();
        }
        LambdaQueryWrapper<PmMember> mw = new LambdaQueryWrapper<>();
        mw.select(PmMember::getProjectId).eq(PmMember::getUserId, userId);
        return memberRepository.selectList(mw).stream().map(PmMember::getProjectId).toList();
    }
}
