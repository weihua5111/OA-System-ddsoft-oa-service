package org.flowengine.pm.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.pm.application.support.PmPermissionChecker;
import org.flowengine.pm.domain.model.entity.PmChange;
import org.flowengine.pm.domain.model.entity.PmMember;
import org.flowengine.pm.domain.model.entity.PmNotification;
import org.flowengine.pm.domain.model.entity.PmTask;
import org.flowengine.pm.domain.model.entity.PmTaskUser;
import org.flowengine.pm.domain.model.entity.PmWorklog;
import org.flowengine.pm.domain.repository.PmChangeRepository;
import org.flowengine.pm.domain.repository.PmMemberRepository;
import org.flowengine.pm.domain.repository.PmNotificationRepository;
import org.flowengine.pm.domain.repository.PmTaskRepository;
import org.flowengine.pm.domain.repository.PmTaskUserRepository;
import org.flowengine.pm.domain.repository.PmWorklogRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 我的工作应用服务（20261127-chenweihua，契约 05 §29，B12）
 * <p>
 * tasks=我负责（assignee_id）或参与（pm_task_user）；安全角色任务按我的项目角色过滤，
 * 与任务列表同口径，避免「我的工作」成为安全任务的旁路。
 * approvals=待我审批：我是 owner/admin 项目的 submitted 工时 + 我是 owner 项目的 pending 变更。
 */
@Service
@RequiredArgsConstructor
public class PmMyApplicationService {

    private static final int MAX_PAGE_SIZE = 1000;

    private final PmTaskRepository taskRepository;
    private final PmTaskUserRepository taskUserRepository;
    private final PmMemberRepository memberRepository;
    private final PmWorklogRepository worklogRepository;
    private final PmChangeRepository changeRepository;
    private final PmNotificationRepository notificationRepository;
    private final PmPermissionChecker permission;

    public Map<String, Object> tasks(String status, Integer pageNum, Integer pageSize) {
        int pn = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int ps = pageSize == null || pageSize < 1 ? 10 : Math.min(pageSize, MAX_PAGE_SIZE);
        List<PmTask> mine = myTasks();
        Map<Long, String> myRoles = myRoles();
        boolean superAdmin = permission.isSuperAdmin();
        List<PmTask> filtered = new ArrayList<>();
        for (PmTask t : mine) {
            if (!securityVisible(t, myRoles, superAdmin)) {
                continue;
            }
            // status 兼容状态 key 与四类别（前端筛选项两种口径都可能传）
            if (status != null && !status.isBlank()
                    && !status.equals(t.getStatus()) && !status.equals(t.getStatusCategory())) {
                continue;
            }
            filtered.add(t);
        }
        // 工作队列口径：未完成在前，按计划结束日升序（无日期沉底），同日期新任务优先
        filtered.sort(Comparator
                .comparing((PmTask t) -> "done".equals(t.getStatusCategory()) || "closed".equals(t.getStatusCategory()))
                .thenComparing(t -> t.getPlannedEnd() == null ? LocalDate.MAX : t.getPlannedEnd())
                .thenComparing(PmTask::getCreateTime, Comparator.nullsLast(Comparator.reverseOrder())));
        int total = filtered.size();
        int from = Math.min((pn - 1) * ps, total);
        int to = Math.min(from + ps, total);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("total", total);
        out.put("pageNum", pn);
        out.put("pageSize", ps);
        out.put("rows", filtered.subList(from, to));
        return out;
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
        if (superAdmin) {
            LambdaQueryWrapper<PmWorklog> w = new LambdaQueryWrapper<>();
            w.eq(PmWorklog::getStatus, "submitted").orderByDesc(PmWorklog::getCreateTime);
            worklogs = worklogRepository.selectList(w);
        } else if (adminProjects.isEmpty()) {
            worklogs = List.of();
        } else {
            LambdaQueryWrapper<PmWorklog> w = new LambdaQueryWrapper<>();
            w.in(PmWorklog::getProjectId, adminProjects);
            w.eq(PmWorklog::getStatus, "submitted").orderByDesc(PmWorklog::getCreateTime);
            worklogs = worklogRepository.selectList(w);
        }
        List<PmChange> changes;
        if (superAdmin) {
            LambdaQueryWrapper<PmChange> w = new LambdaQueryWrapper<>();
            w.eq(PmChange::getStatus, "pending").orderByDesc(PmChange::getCreateTime);
            changes = changeRepository.selectList(w);
        } else if (ownerProjects.isEmpty()) {
            changes = List.of();
        } else {
            LambdaQueryWrapper<PmChange> w = new LambdaQueryWrapper<>();
            w.in(PmChange::getProjectId, ownerProjects);
            w.eq(PmChange::getStatus, "pending").orderByDesc(PmChange::getCreateTime);
            changes = changeRepository.selectList(w);
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("worklogs", worklogs);
        out.put("changes", changes);
        return out;
    }

    public Map<String, Object> dashboard() {
        List<PmTask> mine = myTasks();
        Map<Long, String> myRoles = myRoles();
        boolean superAdmin = permission.isSuperAdmin();
        LocalDate today = LocalDate.now();
        int total = 0;
        int doing = 0;
        int dueToday = 0;
        int overdue = 0;
        for (PmTask t : mine) {
            if (!securityVisible(t, myRoles, superAdmin)) {
                continue;
            }
            total++;
            if ("doing".equals(t.getStatusCategory())) {
                doing++;
            }
            boolean open = !"done".equals(t.getStatusCategory()) && !"closed".equals(t.getStatusCategory());
            if (open && t.getPlannedEnd() != null) {
                if (t.getPlannedEnd().isEqual(today)) {
                    dueToday++;
                } else if (t.getPlannedEnd().isBefore(today)) {
                    overdue++;
                }
            }
        }
        LambdaQueryWrapper<PmNotification> nw = new LambdaQueryWrapper<>();
        nw.eq(PmNotification::getUserId, LoginHelper.getUserId()).eq(PmNotification::getIsRead, "0");
        long unread = notificationRepository.selectCount(nw);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("taskTotal", total);
        out.put("doing", doing);
        out.put("dueToday", dueToday);
        out.put("overdue", overdue);
        out.put("unreadNotifications", unread);
        return out;
    }

    /** 我负责或参与的任务全集（批量取回内存组装，禁 N+1） */
    private List<PmTask> myTasks() {
        Long me = LoginHelper.getUserId();
        LambdaQueryWrapper<PmTaskUser> uw = new LambdaQueryWrapper<>();
        uw.eq(PmTaskUser::getUserId, me);
        Set<Long> taskIds = new HashSet<>();
        for (PmTaskUser u : taskUserRepository.selectList(uw)) {
            taskIds.add(u.getTaskId());
        }
        LambdaQueryWrapper<PmTask> w = new LambdaQueryWrapper<>();
        w.and(x -> {
            x.eq(PmTask::getAssigneeId, me);
            if (!taskIds.isEmpty()) {
                x.or().in(PmTask::getId, taskIds);
            }
        });
        w.orderByDesc(PmTask::getCreateTime);
        return taskRepository.selectList(w);
    }

    private boolean securityVisible(PmTask t, Map<Long, String> myRoles, boolean superAdmin) {
        if (t.getSecurityRole() == null || superAdmin) {
            return true;
        }
        String role = myRoles.get(t.getProjectId());
        return "owner".equals(role) || "admin".equals(role) || t.getSecurityRole().equals(role);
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