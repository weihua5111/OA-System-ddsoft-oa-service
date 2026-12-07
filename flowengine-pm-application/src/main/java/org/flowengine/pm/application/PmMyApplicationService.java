package org.flowengine.pm.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.pm.application.support.PmPermissionChecker;
import org.flowengine.pm.domain.model.entity.PmChange;
import org.flowengine.pm.domain.model.entity.PmMember;
import org.flowengine.pm.domain.model.entity.PmNotification;
import org.flowengine.pm.domain.model.entity.PmTask;
import org.flowengine.pm.domain.model.entity.PmWorklog;
import org.flowengine.pm.domain.repository.PmChangeRepository;
import org.flowengine.pm.domain.repository.PmMemberRepository;
import org.flowengine.pm.domain.repository.PmNotificationRepository;
import org.flowengine.pm.domain.repository.PmTaskRepository;
import org.flowengine.pm.domain.repository.PmWorklogRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 我的工作应用服务（契约 05 §29，B12）
 * <p>
 * 依赖：PmTaskRepository / PmWorklogRepository / PmChangeRepository / PmNotificationRepository / PmMemberRepository。
 * 被依赖：PmMyController、总览页 KPI 与今日关注。
 * 约束：20261206-chenweihua 任务查询改为条件构造 + 数据库分页，不再把我的任务全集捞进内存；
 * 到期任务独立成端点，保证总览 KPI 与关注列表共用同一套可见性口径。
 */
@Service
@RequiredArgsConstructor
public class PmMyApplicationService {

    private static final int MAX_PAGE_SIZE = 1000;

    private final PmTaskRepository taskRepository;
    private final PmWorklogRepository worklogRepository;
    private final PmChangeRepository changeRepository;
    private final PmNotificationRepository notificationRepository;
    private final PmMemberRepository memberRepository;
    private final PmPermissionChecker permission;

    public Map<String, Object> tasks(String status, Integer pageNum, Integer pageSize) {
        int pn = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int ps = pageSize == null || pageSize < 1 ? 10 : Math.min(pageSize, MAX_PAGE_SIZE);
        LambdaQueryWrapper<PmTask> w = myTaskWrapper();
        if (status != null && !status.isBlank()) {
            w.and(x -> x.eq(PmTask::getStatus, status).or().eq(PmTask::getStatusCategory, status));
        }
        // 20261206-chenweihua：固定排序片段只含常量列名，无外部输入；把未完成任务排在前面
        // 20261207-chenweihua：collab_task 表里这两列的真实列名带 pm_ 前缀（PmTask 实体 @TableField 同此），
        // 原来写成 status_category / planned_end 会报 "column does not exist"；ORDER BY 表达式里也不能用别名。
        w.last("ORDER BY CASE WHEN pm_status_category IN ('done','closed') THEN 1 ELSE 0 END, pm_planned_end NULLS LAST, create_time DESC");
        return pageResult(taskRepository.selectPage(new Page<>(pn, ps), w), pn, ps);
    }

    /** 20261206-chenweihua：总览「今日关注」查询，未完成且计划结束日不晚于今天，与 dashboard 共用可见性 */
    public Map<String, Object> dueTasks(Integer pageNum, Integer pageSize) {
        int pn = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int ps = pageSize == null || pageSize < 1 ? 10 : Math.min(pageSize, MAX_PAGE_SIZE);
        LambdaQueryWrapper<PmTask> w = myTaskWrapper();
        openOnly(w);
        w.le(PmTask::getPlannedEnd, LocalDate.now());
        w.orderByAsc(PmTask::getPlannedEnd).orderByDesc(PmTask::getCreateTime);
        return pageResult(taskRepository.selectPage(new Page<>(pn, ps), w), pn, ps);
    }

    public Map<String, Object> approvals() {
        Long me = LoginHelper.getUserId();
        Set<Long> adminProjects = new HashSet<>();
        Set<Long> ownerProjects = new HashSet<>();
        LambdaQueryWrapper<PmMember> mw = new LambdaQueryWrapper<>();
        mw.eq(PmMember::getUserId, me).in(PmMember::getRoleCode, List.of("owner", "admin"));
        for (PmMember m : memberRepository.selectList(mw)) {
            adminProjects.add(m.getProjectId());
            if ("owner".equals(m.getRoleCode())) {
                ownerProjects.add(m.getProjectId());
            }
        }
        boolean superAdmin = permission.isSuperAdmin();
        List<PmWorklog> worklogs;
        if (!superAdmin && adminProjects.isEmpty()) {
            worklogs = List.of();
        } else {
            LambdaQueryWrapper<PmWorklog> w = new LambdaQueryWrapper<>();
            w.eq(PmWorklog::getStatus, "submitted").orderByDesc(PmWorklog::getCreateTime)
                    .last("LIMIT " + MAX_PAGE_SIZE);
            if (!superAdmin) {
                w.in(PmWorklog::getProjectId, adminProjects);
            }
            worklogs = worklogRepository.selectList(w);
        }
        List<PmChange> changes;
        if (!superAdmin && ownerProjects.isEmpty()) {
            changes = List.of();
        } else {
            LambdaQueryWrapper<PmChange> w = new LambdaQueryWrapper<>();
            w.eq(PmChange::getStatus, "pending").orderByDesc(PmChange::getCreateTime)
                    .last("LIMIT " + MAX_PAGE_SIZE);
            if (!superAdmin) {
                w.in(PmChange::getProjectId, ownerProjects);
            }
            changes = changeRepository.selectList(w);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("worklogs", worklogs);
        out.put("changes", changes);
        return out;
    }

    public Map<String, Object> dashboard() {
        LocalDate today = LocalDate.now();
        LambdaQueryWrapper<PmTask> totalW = myTaskWrapper();
        LambdaQueryWrapper<PmTask> doingW = myTaskWrapper();
        doingW.eq(PmTask::getStatusCategory, "doing");
        LambdaQueryWrapper<PmTask> dueW = myTaskWrapper();
        openOnly(dueW);
        dueW.eq(PmTask::getPlannedEnd, today);
        LambdaQueryWrapper<PmTask> overdueW = myTaskWrapper();
        openOnly(overdueW);
        overdueW.lt(PmTask::getPlannedEnd, today);

        LambdaQueryWrapper<PmNotification> nw = new LambdaQueryWrapper<>();
        nw.eq(PmNotification::getUserId, LoginHelper.getUserId()).eq(PmNotification::getIsRead, "0");

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("taskTotal", taskRepository.selectCount(totalW));
        out.put("doing", taskRepository.selectCount(doingW));
        out.put("dueToday", taskRepository.selectCount(dueW));
        out.put("overdue", taskRepository.selectCount(overdueW));
        out.put("unreadNotifications", notificationRepository.selectCount(nw));
        return out;
    }

    /** 20261206-chenweihua：参与人用 EXISTS 下推，避免先取回全部 task_id 再 IN */
    private LambdaQueryWrapper<PmTask> myTaskWrapper() {
        Long me = LoginHelper.getUserId();
        LambdaQueryWrapper<PmTask> w = new LambdaQueryWrapper<>();
        w.and(x -> x.eq(PmTask::getAssigneeId, me)
                .or().apply("EXISTS (SELECT 1 FROM pm_task_user tu WHERE tu.task_id = id AND tu.user_id = {0} AND tu.del_flag = '0')", me));
        applySecurity(w);
        return w;
    }

    /** 20261206-chenweihua：安全角色任务沿用旧口径：无安全角色全员可见；负责人/管理员全见；其余仅同角色可见 */
    private void applySecurity(LambdaQueryWrapper<PmTask> w) {
        if (permission.isSuperAdmin()) {
            return;
        }
        Map<Long, String> roles = myRoles();
        if (roles.isEmpty()) {
            w.isNull(PmTask::getSecurityRole);
            return;
        }
        Set<Long> managers = new HashSet<>();
        Map<Long, String> others = new HashMap<>();
        roles.forEach((projectId, role) -> {
            if ("owner".equals(role) || "admin".equals(role)) {
                managers.add(projectId);
            } else {
                others.put(projectId, role);
            }
        });
        w.and(sec -> {
            sec.isNull(PmTask::getSecurityRole);
            if (!managers.isEmpty()) {
                sec.or().in(PmTask::getProjectId, managers);
            }
            others.forEach((projectId, role) ->
                    sec.or(g -> g.eq(PmTask::getProjectId, projectId).eq(PmTask::getSecurityRole, role)));
        });
    }

    /** 20261206-chenweihua：status_category 为 NULL 的任务按未完成处理，与旧内存口径一致 */
    private void openOnly(LambdaQueryWrapper<PmTask> w) {
        w.and(x -> x.isNull(PmTask::getStatusCategory)
                .or().notIn(PmTask::getStatusCategory, List.of("done", "closed")));
    }

    private Map<String, Object> pageResult(IPage<PmTask> page, int pageNum, int pageSize) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("total", page.getTotal());
        out.put("pageNum", pageNum);
        out.put("pageSize", pageSize);
        out.put("rows", page.getRecords());
        return out;
    }

    private Map<Long, String> myRoles() {
        Long me = LoginHelper.getUserId();
        Map<Long, String> out = new HashMap<>();
        if (me == null) {
            return out;
        }
        LambdaQueryWrapper<PmMember> w = new LambdaQueryWrapper<>();
        w.eq(PmMember::getUserId, me);
        for (PmMember m : memberRepository.selectList(w)) {
            out.put(m.getProjectId(), m.getRoleCode());
        }
        return out;
    }
}
