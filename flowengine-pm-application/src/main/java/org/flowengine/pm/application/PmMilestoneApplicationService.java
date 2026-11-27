package org.flowengine.pm.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.pm.application.support.PmActivityRecorder;
import org.flowengine.pm.application.support.PmRecycleRecorder;
import org.flowengine.pm.application.support.PmNoticeSender;
import org.flowengine.pm.application.support.PmPermissionChecker;
import org.flowengine.pm.domain.model.entity.PmMilestone;
import org.flowengine.pm.domain.model.entity.PmProject;
import org.flowengine.pm.domain.repository.PmMilestoneRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 里程碑应用服务（20261127-chenweihua，契约 05 §7）
 * <p>
 * 达成判定=验收通过：accepted 才写 actual_date（当天）；验收结论只能走 accept，
 * 普通编辑不放开 acceptance_status/actual_date，防止绕过验收改写达成事实。
 */
@Service
@RequiredArgsConstructor
public class PmMilestoneApplicationService {

    private final PmMilestoneRepository milestoneRepository;
    private final PmPermissionChecker permission;
    private final PmActivityRecorder activityRecorder;
    private final PmRecycleRecorder recycleRecorder;
    private final PmNoticeSender noticeSender;

    public IPage<PmMilestone> page(Long projectId, Integer pageNum, Integer pageSize) {
        permission.requireView(projectId);
        int pn = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int ps = pageSize == null || pageSize < 1 ? 10 : Math.min(pageSize, 1000);
        LambdaQueryWrapper<PmMilestone> w = new LambdaQueryWrapper<>();
        // 列表不带 description 大字段
        w.select(PmMilestone::getId, PmMilestone::getProjectId, PmMilestone::getName,
                PmMilestone::getPlannedDate, PmMilestone::getActualDate, PmMilestone::getOwnerId,
                PmMilestone::getOwnerName, PmMilestone::getDeliverable, PmMilestone::getAcceptorId,
                PmMilestone::getAcceptorName, PmMilestone::getAcceptanceStatus, PmMilestone::getTaskId,
                PmMilestone::getVersion, PmMilestone::getCreateTime);
        w.eq(PmMilestone::getProjectId, projectId).orderByAsc(PmMilestone::getPlannedDate);
        return milestoneRepository.selectPage(new Page<>(pn, ps), w);
    }

    public PmMilestone get(Long id) {
        PmMilestone m = requireMilestone(id);
        permission.requireView(m.getProjectId());
        return m;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long insert(PmMilestone entity) {
        if (entity.getProjectId() == null) {
            throw new ServiceException("项目ID不能为空");
        }
        permission.requireWritable(entity.getProjectId());
        permission.require(entity.getProjectId(), "milestone:manage");
        if (StringUtils.isBlank(entity.getName())) {
            throw new ServiceException("里程碑名称不能为空");
        }
        if (entity.getPlannedDate() == null) {
            throw new ServiceException("计划日期不能为空");
        }
        entity.setActualDate(null);
        entity.setAcceptanceStatus("pending");
        entity.setVersion(0);
        entity.setTenantId(LoginHelper.getTenantId());
        entity.setCreateBy(LoginHelper.getUserIdStr());
        entity.setCreateTime(LocalDateTime.now());
        entity.setDelFlag("0");
        milestoneRepository.insert(entity);
        activityRecorder.record(entity.getProjectId(), "milestone", entity.getId(), "create", null);
        return entity.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public Integer update(PmMilestone entity) {
        PmMilestone existing = requireMilestone(entity.getId());
        permission.requireWritable(existing.getProjectId());
        permission.require(existing.getProjectId(), "milestone:manage");
        if (entity.getName() != null && StringUtils.isBlank(entity.getName())) {
            throw new ServiceException("里程碑名称不能为空");
        }
        PmMilestone patch = new PmMilestone();
        patch.setId(existing.getId());
        patch.setName(entity.getName());
        patch.setPlannedDate(entity.getPlannedDate());
        patch.setOwnerId(entity.getOwnerId());
        patch.setOwnerName(entity.getOwnerName());
        patch.setDeliverable(entity.getDeliverable());
        patch.setAcceptorId(entity.getAcceptorId());
        patch.setAcceptorName(entity.getAcceptorName());
        patch.setTaskId(entity.getTaskId());
        patch.setDescription(entity.getDescription());
        patch.setUpdateBy(LoginHelper.getUserIdStr());
        patch.setUpdateTime(LocalDateTime.now());
        int rows = milestoneRepository.updateWithVersion(patch, entity.getVersion());
        if (rows == 0) {
            throw new ServiceException(entity.getVersion() != null ? "里程碑已被其他人修改，请刷新后重试" : "里程碑不存在或已被删除",
                    entity.getVersion() != null ? 409 : 500);
        }
        List<Map<String, Object>> diffs = activityRecorder.newDiffs();
        if (entity.getName() != null) {
            PmActivityRecorder.addIfChanged(diffs, "name", existing.getName(), entity.getName());
        }
        if (entity.getPlannedDate() != null) {
            PmActivityRecorder.addIfChanged(diffs, "plannedDate", existing.getPlannedDate(), entity.getPlannedDate());
        }
        if (entity.getOwnerId() != null) {
            PmActivityRecorder.addIfChanged(diffs, "ownerId", existing.getOwnerId(), entity.getOwnerId());
        }
        activityRecorder.record(existing.getProjectId(), "milestone", existing.getId(), "update", diffs);
        return (existing.getVersion() == null ? 0 : existing.getVersion()) + 1;
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的里程碑");
        }
        List<PmMilestone> milestones = milestoneRepository.selectByIds(ids);
        if (milestones.isEmpty()) {
            throw new ServiceException("里程碑不存在或已被删除");
        }
        Set<Long> checked = new HashSet<>();
        for (PmMilestone m : milestones) {
            if (checked.add(m.getProjectId())) {
                permission.requireWritable(m.getProjectId());
                permission.require(m.getProjectId(), "milestone:manage");
            }
        }
        milestoneRepository.deleteByIds(ids);
        for (PmMilestone m : milestones) {
            recycleRecorder.record(m.getProjectId(), "milestone", m.getId(), m.getName(),
                    Map.of("pm_milestone", List.of(m.getId())));
            activityRecorder.record(m.getProjectId(), "milestone", m.getId(), "delete", null);
        }
    }

    /** 验收：accepted 写 actual_date=今天；rejected 必填意见；已通过不可重复验收 */
    @Transactional(rollbackFor = Exception.class)
    public void accept(Long id, String result, String note) {
        PmMilestone existing = requireMilestone(id);
        permission.requireWritable(existing.getProjectId());
        permission.require(existing.getProjectId(), "milestone:manage");
        if (!"accepted".equals(result) && !"rejected".equals(result)) {
            throw new ServiceException("验收结论只能是 accepted/rejected");
        }
        if ("rejected".equals(result) && StringUtils.isBlank(note)) {
            throw new ServiceException("验收不通过必须填写意见");
        }
        if ("accepted".equals(existing.getAcceptanceStatus())) {
            throw new ServiceException("该里程碑已验收通过，不可重复验收");
        }
        PmMilestone patch = new PmMilestone();
        patch.setId(id);
        patch.setAcceptanceStatus(result);
        patch.setAcceptorId(LoginHelper.getUserId());
        patch.setAcceptorName(LoginHelper.getNickName());
        if ("accepted".equals(result)) {
            patch.setActualDate(LocalDate.now());
        }
        patch.setUpdateBy(LoginHelper.getUserIdStr());
        patch.setUpdateTime(LocalDateTime.now());
        int rows = milestoneRepository.updateWithVersion(patch, existing.getVersion());
        if (rows == 0) {
            throw new ServiceException("里程碑已被其他人修改，请刷新后重试", 409);
        }
        List<Map<String, Object>> diffs = activityRecorder.newDiffs();
        PmActivityRecorder.addIfChanged(diffs, "acceptanceStatus", existing.getAcceptanceStatus(), result);
        if (StringUtils.isNotBlank(note)) {
            diffs.add(PmActivityRecorder.diff("note", null, note));
        }
        activityRecorder.record(existing.getProjectId(), "milestone", id, "accept:" + result, diffs);
        PmProject p = permission.requireProject(existing.getProjectId());
        noticeSender.send(existing.getOwnerId(), existing.getProjectId(), "milestone_accept", "里程碑验收结论",
                "里程碑「" + existing.getName() + "」（项目：" + p.getName() + "）验收结论："
                        + ("accepted".equals(result) ? "通过" : "不通过")
                        + (StringUtils.isBlank(note) ? "" : "（" + note + "）"),
                "milestone", id);
    }

    private PmMilestone requireMilestone(Long id) {
        PmMilestone m = milestoneRepository.selectById(id);
        if (m == null) {
            throw new ServiceException("里程碑不存在或已被删除");
        }
        return m;
    }
}