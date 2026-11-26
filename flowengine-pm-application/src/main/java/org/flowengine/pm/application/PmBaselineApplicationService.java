package org.flowengine.pm.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.pm.application.support.PmActivityRecorder;
import org.flowengine.pm.application.support.PmNoticeSender;
import org.flowengine.pm.application.support.PmPermissionChecker;
import org.flowengine.pm.domain.model.entity.PmBaseline;
import org.flowengine.pm.domain.model.entity.PmBaselineItem;
import org.flowengine.pm.domain.model.entity.PmChange;
import org.flowengine.pm.domain.model.entity.PmMember;
import org.flowengine.pm.domain.model.entity.PmMilestone;
import org.flowengine.pm.domain.model.entity.PmProject;
import org.flowengine.pm.domain.model.entity.PmTask;
import org.flowengine.pm.domain.repository.PmBaselineItemRepository;
import org.flowengine.pm.domain.repository.PmBaselineRepository;
import org.flowengine.pm.domain.repository.PmChangeRepository;
import org.flowengine.pm.domain.repository.PmMemberRepository;
import org.flowengine.pm.domain.repository.PmMilestoneRepository;
import org.flowengine.pm.domain.repository.PmTaskRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 基线应用服务（20261127-chenweihua，B5 契约 05 §10）
 * <p>
 * freeze/reset 共用快照逻辑：全量任务计划四要素 + 里程碑计划日期落 pm_baseline_item，
 * version_no 项目内递增。reset 必须挂已批准变更单，保证基线漂移可追溯。
 */
@Service
@RequiredArgsConstructor
public class PmBaselineApplicationService {

    private final PmBaselineRepository baselineRepository;
    private final PmBaselineItemRepository baselineItemRepository;
    private final PmTaskRepository taskRepository;
    private final PmMilestoneRepository milestoneRepository;
    private final PmChangeRepository changeRepository;
    private final PmMemberRepository memberRepository;
    private final PmPermissionChecker permission;
    private final PmActivityRecorder activityRecorder;
    private final PmNoticeSender noticeSender;

    public List<PmBaseline> list(Long projectId) {
        permission.requireView(projectId);
        LambdaQueryWrapper<PmBaseline> w = new LambdaQueryWrapper<>();
        w.eq(PmBaseline::getProjectId, projectId);
        w.orderByDesc(PmBaseline::getVersionNo);
        return baselineRepository.selectList(w);
    }

    @Transactional(rollbackFor = Exception.class)
    public Long freeze(Long projectId, String name, String remark) {
        PmProject project = permission.requireProject(projectId);
        Long baselineId = snapshot(projectId, name, remark, null, "freeze");
        // 冻结是全员事件：通知项目成员对齐新计划口径
        for (PmMember m : memberRepository.selectByProjectId(projectId)) {
            noticeSender.send(m.getUserId(), projectId, "baseline_freeze", "项目基线已冻结",
                    project.getName() + " 已冻结新基线，请以此为准跟踪计划偏差", "baseline", baselineId);
        }
        return baselineId;
    }

    /** 重置基线：必须关联已批准变更单，否则拒绝——防止绕过变更控制私改基准 */
    @Transactional(rollbackFor = Exception.class)
    public Long reset(Long changeId, String name) {
        if (changeId == null) {
            throw new ServiceException("重置基线必须关联变更单");
        }
        PmChange change = changeRepository.selectById(changeId);
        if (change == null) {
            throw new ServiceException("变更单不存在或已被删除");
        }
        if (!"approved".equals(change.getStatus())) {
            throw new ServiceException("只有已批准的变更单才能用于重置基线");
        }
        // 20261127-chenweihua：一张变更单只许重设一次基线，防止同一批准反复改基准
        if (change.getBaselineId() != null) {
            throw new ServiceException("该变更单已用于重设基线，不可重复使用");
        }
        Long baselineId = snapshot(change.getProjectId(), name, null, changeId, "reset");
        PmChange patch = new PmChange();
        patch.setId(changeId);
        patch.setBaselineId(baselineId);
        patch.setUpdateBy(LoginHelper.getUserIdStr());
        patch.setUpdateTime(LocalDateTime.now());
        changeRepository.updateWithVersion(patch, change.getVersion());
        return baselineId;
    }

    private Long snapshot(Long projectId, String name, String remark, Long changeId, String action) {
        permission.requireWritable(projectId);
        permission.require(projectId, "baseline:manage");
        int nextVersion = baselineRepository.selectByProjectId(projectId).stream()
                .mapToInt(b -> b.getVersionNo() == null ? 0 : b.getVersionNo())
                .max().orElse(0) + 1;
        PmBaseline baseline = new PmBaseline();
        baseline.setProjectId(projectId);
        baseline.setVersionNo(nextVersion);
        baseline.setName(StringUtils.isBlank(name) ? "基线 V" + nextVersion : name);
        baseline.setChangeId(changeId);
        baseline.setFrozenId(LoginHelper.getUserId());
        baseline.setFrozenName(LoginHelper.getNickName());
        baseline.setFrozenAt(LocalDateTime.now());
        baseline.setRemark(remark);
        baseline.setTenantId(LoginHelper.getTenantId());
        baseline.setCreateBy(LoginHelper.getUserIdStr());
        baseline.setCreateTime(LocalDateTime.now());
        baseline.setDelFlag("0");
        baselineRepository.insert(baseline);

        for (PmTask t : taskRepository.selectByProjectId(projectId)) {
            insertItem(baseline, "task", t.getId(), t.getPlannedStart(), t.getPlannedEnd(),
                    t.getDurationDays(), t.getEstimatedHours());
        }
        // 里程碑是单日节点：起止同 planned_date
        for (PmMilestone m : milestoneRepository.selectByProjectId(projectId)) {
            insertItem(baseline, "milestone", m.getId(), m.getPlannedDate(), m.getPlannedDate(), 0, null);
        }
        List<Map<String, Object>> diffs = activityRecorder.newDiffs();
        diffs.add(PmActivityRecorder.diff("versionNo", nextVersion - 1, nextVersion));
        if (changeId != null) {
            diffs.add(PmActivityRecorder.diff("changeId", null, changeId));
        }
        activityRecorder.record(projectId, "baseline", baseline.getId(), action, diffs);
        return baseline.getId();
    }

    private void insertItem(PmBaseline baseline, String objectType, Long objectId,
                            LocalDate plannedStart, LocalDate plannedEnd,
                            Integer durationDays, BigDecimal estimatedHours) {
        PmBaselineItem item = new PmBaselineItem();
        item.setBaselineId(baseline.getId());
        item.setProjectId(baseline.getProjectId());
        item.setObjectType(objectType);
        item.setObjectId(objectId);
        item.setPlannedStart(plannedStart);
        item.setPlannedEnd(plannedEnd);
        item.setDurationDays(durationDays);
        item.setEstimatedHours(estimatedHours);
        item.setTenantId(LoginHelper.getTenantId());
        item.setCreateBy(LoginHelper.getUserIdStr());
        item.setCreateTime(LocalDateTime.now());
        item.setDelFlag("0");
        baselineItemRepository.insert(item);
    }

    /** 偏差表：偏差天数 = 当前 planned_end − 基线 planned_end（日历天，正数即延后） */
    public List<Map<String, Object>> compare(Long baselineId) {
        PmBaseline baseline = baselineRepository.selectById(baselineId);
        if (baseline == null) {
            throw new ServiceException("基线不存在或已被删除");
        }
        permission.requireView(baseline.getProjectId());
        LambdaQueryWrapper<PmBaselineItem> iw = new LambdaQueryWrapper<>();
        iw.eq(PmBaselineItem::getBaselineId, baselineId);
        List<PmBaselineItem> items = baselineItemRepository.selectList(iw);
        // 批量取回当前对象内存组装，避免逐行查库
        Map<Long, PmTask> taskMap = taskRepository.selectByProjectId(baseline.getProjectId()).stream()
                .collect(Collectors.toMap(PmTask::getId, Function.identity()));
        Map<Long, PmMilestone> milestoneMap = milestoneRepository.selectByProjectId(baseline.getProjectId()).stream()
                .collect(Collectors.toMap(PmMilestone::getId, Function.identity()));
        List<Map<String, Object>> rows = new ArrayList<>();
        for (PmBaselineItem item : items) {
            String name = null;
            LocalDate currentStart = null;
            LocalDate currentEnd = null;
            boolean deleted = false;
            if ("task".equals(item.getObjectType())) {
                PmTask t = taskMap.get(item.getObjectId());
                if (t != null) {
                    name = t.getTitle();
                    currentStart = t.getPlannedStart();
                    currentEnd = t.getPlannedEnd();
                } else {
                    deleted = true;
                }
            } else {
                PmMilestone m = milestoneMap.get(item.getObjectId());
                if (m != null) {
                    name = m.getName();
                    currentStart = m.getPlannedDate();
                    currentEnd = m.getPlannedDate();
                } else {
                    deleted = true;
                }
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("objectType", item.getObjectType());
            row.put("objectId", String.valueOf(item.getObjectId()));
            row.put("name", deleted ? "（已删除）" : name);
            row.put("baselineStart", item.getPlannedStart());
            row.put("baselineEnd", item.getPlannedEnd());
            row.put("currentStart", currentStart);
            row.put("currentEnd", currentEnd);
            row.put("deviationDays", currentEnd != null && item.getPlannedEnd() != null
                    ? ChronoUnit.DAYS.between(item.getPlannedEnd(), currentEnd) : null);
            row.put("deleted", deleted);
            rows.add(row);
        }
        return rows;
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的基线");
        }
        List<PmBaseline> baselines = baselineRepository.selectByIds(ids);
        for (PmBaseline b : baselines) {
            permission.requireWritable(b.getProjectId());
            permission.require(b.getProjectId(), "baseline:manage");
        }
        // 明细随头同批逻辑删，避免孤儿快照行
        LambdaQueryWrapper<PmBaselineItem> iw = new LambdaQueryWrapper<>();
        iw.select(PmBaselineItem::getId);
        iw.in(PmBaselineItem::getBaselineId, ids);
        List<Long> itemIds = baselineItemRepository.selectList(iw).stream().map(PmBaselineItem::getId).toList();
        if (!itemIds.isEmpty()) {
            baselineItemRepository.deleteByIds(itemIds);
        }
        baselineRepository.deleteByIds(ids);
        for (PmBaseline b : baselines) {
            activityRecorder.record(b.getProjectId(), "baseline", b.getId(), "delete", null);
        }
    }
}