package org.flowengine.pm.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.pm.application.support.PmActivityRecorder;
import org.flowengine.pm.application.support.PmBizSeqAllocator;
import org.flowengine.pm.application.support.PmRecycleRecorder;
import org.flowengine.pm.application.support.PmNoticeSender;
import org.flowengine.pm.application.support.PmPermissionChecker;
import org.flowengine.pm.domain.model.entity.PmChange;
import org.flowengine.pm.domain.model.entity.PmProject;
import org.flowengine.pm.domain.model.entity.PmTask;
import org.flowengine.pm.domain.repository.PmChangeRepository;
import org.flowengine.pm.domain.repository.PmTaskRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 变更请求应用服务（20261127-chenweihua，契约 05 §15）
 * <p>
 * 影响分析五项创建必填——没有影响评估的变更不允许进入决议流程。
 * 决议人限 change:decide（负责人/管理员）；approved 通知项目经理可重设基线，
 * 基线重设本身走 /pm/baseline/reset（B 基线簇），这里只留 implementTaskId/baselineId 关联位。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PmChangeApplicationService {

    private static final int MAX_PAGE_SIZE = 1000;

    private final PmChangeRepository changeRepository;
    private final PmTaskRepository taskRepository;
    private final PmPermissionChecker permission;
    private final PmActivityRecorder activityRecorder;
    private final PmRecycleRecorder recycleRecorder;
    private final PmNoticeSender noticeSender;
    private final PmBizSeqAllocator bizSeq;

    public IPage<PmChange> page(Integer pageNum, Integer pageSize, Long projectId, String status) {
        if (projectId == null) {
            throw new ServiceException("projectId 不能为空");
        }
        permission.requireView(projectId);
        int pn = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int ps = pageSize == null || pageSize < 1 ? 10 : Math.min(pageSize, MAX_PAGE_SIZE);
        LambdaQueryWrapper<PmChange> w = new LambdaQueryWrapper<>();
        // 列表排除 description/reason 大字段，详情再取全文
        w.select(PmChange::getId, PmChange::getProjectId, PmChange::getChangeCode, PmChange::getTitle,
                PmChange::getSource, PmChange::getImpactScope, PmChange::getImpactDays, PmChange::getImpactCost,
                PmChange::getImpactResource, PmChange::getImpactRisk, PmChange::getStatus,
                PmChange::getDecidedId, PmChange::getDecidedName, PmChange::getDecidedAt,
                PmChange::getImplementTaskId, PmChange::getBaselineId, PmChange::getVersion, PmChange::getCreateTime);
        w.eq(PmChange::getProjectId, projectId);
        w.eq(StringUtils.isNotBlank(status), PmChange::getStatus, status);
        w.orderByDesc(PmChange::getCreateTime);
        return changeRepository.selectPage(new Page<>(pn, ps), w);
    }

    public PmChange get(Long id) {
        PmChange change = changeRepository.selectById(id);
        if (change == null) {
            throw new ServiceException("变更请求不存在或已被删除");
        }
        permission.requireView(change.getProjectId());
        return change;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long insert(PmChange entity) {
        if (entity.getProjectId() == null) {
            throw new ServiceException("projectId 不能为空");
        }
        if (StringUtils.isBlank(entity.getTitle())) {
            throw new ServiceException("变更标题不能为空");
        }
        permission.requireWritable(entity.getProjectId());
        permission.require(entity.getProjectId(), "change:create");
        requireImpactAnalysis(entity);
        if (entity.getImplementTaskId() != null) {
            requireTaskInProject(entity.getImplementTaskId(), entity.getProjectId());
        }
        entity.setChangeCode(bizSeq.nextCode(entity.getProjectId(), PmBizSeqAllocator.Kind.CHANGE));
        entity.setStatus("pending");
        // 决议字段只由 decide 写入；baselineId 由基线重设回填
        entity.setDecidedId(null);
        entity.setDecidedName(null);
        entity.setDecidedAt(null);
        entity.setDecisionNote(null);
        entity.setBaselineId(null);
        entity.setVersion(0);
        entity.setTenantId(LoginHelper.getTenantId());
        entity.setCreateBy(LoginHelper.getUserIdStr());
        entity.setCreateTime(LocalDateTime.now());
        entity.setDelFlag("0");
        changeRepository.insert(entity);
        activityRecorder.record(entity.getProjectId(), "change", entity.getId(), "create", null);
        PmProject project = permission.requireProject(entity.getProjectId());
        noticeSender.send(project.getManagerId(), entity.getProjectId(), "change_submit", "变更请求待决议",
                entity.getChangeCode() + " " + entity.getTitle() + " 已提交，请决议", "change", entity.getId());
        return entity.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public Integer update(PmChange entity) {
        PmChange existing = changeRepository.selectById(entity.getId());
        if (existing == null) {
            throw new ServiceException("变更请求不存在或已被删除");
        }
        permission.requireWritable(existing.getProjectId());
        permission.require(existing.getProjectId(), "change:edit");
        if (!"pending".equals(existing.getStatus())) {
            throw new ServiceException("只有待决议的变更可修改");
        }
        // patch 语义：null 不改；但已传的影响项不允许置空，五项评估必须始终完整
        if (entity.getImpactScope() != null && StringUtils.isBlank(entity.getImpactScope())) {
            throw new ServiceException("影响范围不能置空");
        }
        if (entity.getImpactResource() != null && StringUtils.isBlank(entity.getImpactResource())) {
            throw new ServiceException("资源影响不能置空");
        }
        if (entity.getImpactRisk() != null && StringUtils.isBlank(entity.getImpactRisk())) {
            throw new ServiceException("风险影响不能置空");
        }
        if (entity.getImplementTaskId() != null) {
            requireTaskInProject(entity.getImplementTaskId(), existing.getProjectId());
        }
        PmChange patch = new PmChange();
        patch.setId(existing.getId());
        patch.setTitle(entity.getTitle());
        patch.setSource(entity.getSource());
        patch.setDescription(entity.getDescription());
        patch.setReason(entity.getReason());
        patch.setImpactScope(entity.getImpactScope());
        patch.setImpactDays(entity.getImpactDays());
        patch.setImpactCost(entity.getImpactCost());
        patch.setImpactResource(entity.getImpactResource());
        patch.setImpactRisk(entity.getImpactRisk());
        patch.setImplementTaskId(entity.getImplementTaskId());
        patch.setUpdateBy(LoginHelper.getUserIdStr());
        patch.setUpdateTime(LocalDateTime.now());
        List<Map<String, Object>> diffs = activityRecorder.newDiffs();
        PmActivityRecorder.addIfChanged(diffs, "title", existing.getTitle(),
                entity.getTitle() != null ? entity.getTitle() : existing.getTitle());
        PmActivityRecorder.addIfChanged(diffs, "impactDays", existing.getImpactDays(),
                entity.getImpactDays() != null ? entity.getImpactDays() : existing.getImpactDays());
        PmActivityRecorder.addIfChanged(diffs, "impactCost", existing.getImpactCost(),
                entity.getImpactCost() != null ? entity.getImpactCost() : existing.getImpactCost());
        int rows = changeRepository.updateWithVersion(patch, entity.getVersion());
        if (rows == 0) {
            throw new ServiceException(entity.getVersion() != null ? "变更已被其他人修改，请刷新后重试" : "变更请求不存在或已被删除",
                    entity.getVersion() != null ? 409 : 500);
        }
        activityRecorder.record(existing.getProjectId(), "change", existing.getId(), "update", diffs);
        return (existing.getVersion() == null ? 0 : existing.getVersion()) + 1;
    }

    /** 决议：pending → approved/rejected/deferred；approved 通知项目经理可重设基线 */
    @Transactional(rollbackFor = Exception.class)
    public void decide(Long id, String result, String note) {
        PmChange change = changeRepository.selectById(id);
        if (change == null) {
            throw new ServiceException("变更请求不存在或已被删除");
        }
        permission.requireWritable(change.getProjectId());
        permission.require(change.getProjectId(), "change:decide");
        if (!"pending".equals(change.getStatus())) {
            throw new ServiceException("只有待决议的变更可决议");
        }
        String next = switch (result == null ? "" : result) {
            case "approved", "rejected", "deferred" -> result;
            default -> throw new ServiceException("决议结论只能是 approved/rejected/deferred");
        };
        if (!"approved".equals(next) && StringUtils.isBlank(note)) {
            throw new ServiceException("驳回或暂缓必须填写决议说明");
        }
        PmChange patch = new PmChange();
        patch.setId(id);
        patch.setStatus(next);
        patch.setDecidedId(LoginHelper.getUserId());
        patch.setDecidedName(LoginHelper.getNickName());
        patch.setDecidedAt(LocalDateTime.now());
        patch.setDecisionNote(note);
        patch.setUpdateBy(LoginHelper.getUserIdStr());
        patch.setUpdateTime(LocalDateTime.now());
        int rows = changeRepository.updateWithVersion(patch, change.getVersion());
        if (rows == 0) {
            throw new ServiceException("变更已被其他人修改，请刷新后重试", 409);
        }
        activityRecorder.record(change.getProjectId(), "change", id, "decide:" + next,
                List.of(PmActivityRecorder.diff("status", change.getStatus(), next)));
        PmProject project = permission.requireProject(change.getProjectId());
        if ("approved".equals(next)) {
            noticeSender.send(project.getManagerId(), change.getProjectId(), "change_approved", "变更已批准，可重设基线",
                    change.getChangeCode() + " " + change.getTitle() + " 已批准，如影响进度/成本基线请重设基线",
                    "change", id);
        }
        // 决议结论回执给提出人（createBy 存的是 userId 字符串）
        Long requesterId = parseUserId(change.getCreateBy());
        if (requesterId != null && !requesterId.equals(project.getManagerId())) {
            noticeSender.send(requesterId, change.getProjectId(), "change_decided", "变更决议结论",
                    change.getChangeCode() + " 决议结论：" + next
                            + (StringUtils.isBlank(note) ? "" : "（" + note + "）"), "change", id);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的变更");
        }
        List<PmChange> changes = changeRepository.selectByIds(ids);
        for (PmChange change : changes) {
            permission.requireWritable(change.getProjectId());
            permission.require(change.getProjectId(), "change:delete");
        }
        changeRepository.deleteByIds(ids);
        for (PmChange change : changes) {
            recycleRecorder.record(change.getProjectId(), "change", change.getId(), change.getTitle(),
                    Map.of("pm_change", List.of(change.getId())));
            activityRecorder.record(change.getProjectId(), "change", change.getId(), "delete", null);
        }
    }

    private void requireImpactAnalysis(PmChange entity) {
        if (StringUtils.isBlank(entity.getImpactScope())) {
            throw new ServiceException("影响范围（impactScope）不能为空");
        }
        if (entity.getImpactDays() == null) {
            throw new ServiceException("工期影响天数（impactDays）不能为空");
        }
        if (entity.getImpactCost() == null) {
            throw new ServiceException("成本影响（impactCost）不能为空");
        }
        if (StringUtils.isBlank(entity.getImpactResource())) {
            throw new ServiceException("资源影响（impactResource）不能为空");
        }
        if (StringUtils.isBlank(entity.getImpactRisk())) {
            throw new ServiceException("风险影响（impactRisk）不能为空");
        }
    }

    private void requireTaskInProject(Long taskId, Long projectId) {
        PmTask task = taskRepository.selectById(taskId);
        if (task == null || !projectId.equals(task.getProjectId())) {
            throw new ServiceException("实施任务不存在或不属于本项目");
        }
    }

    private Long parseUserId(String userId) {
        if (StringUtils.isBlank(userId)) {
            return null;
        }
        try {
            return Long.valueOf(userId.trim());
        } catch (NumberFormatException e) {
            log.warn("[PmChange] createBy 非用户ID，跳过回执通知：{}", userId);
            return null;
        }
    }
}