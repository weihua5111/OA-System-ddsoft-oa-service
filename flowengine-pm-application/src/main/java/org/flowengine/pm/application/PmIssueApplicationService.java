package org.flowengine.pm.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.pm.application.support.PmActivityRecorder;
import org.flowengine.pm.application.support.PmBizSeqAllocator;
import org.flowengine.pm.application.support.PmRecycleRecorder;
import org.flowengine.pm.application.support.PmNoticeSender;
import org.flowengine.pm.application.support.PmPermissionChecker;
import org.flowengine.pm.domain.model.entity.PmIssue;
import org.flowengine.pm.domain.model.entity.PmProject;
import org.flowengine.pm.domain.repository.PmIssueRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 问题日志应用服务（20261127-chenweihua，契约 05 §14）
 * <p>
 * escalate 只通知不改状态——超期自动升级由定时任务（B10）驱动，这里提供手动升级通道。
 * riskId 仅由风险 to-issue 回填，问题侧入参忽略，保证双向关联单一写入源。
 */
@Service
@RequiredArgsConstructor
public class PmIssueApplicationService {

    private static final int MAX_PAGE_SIZE = 1000;
    private static final Set<String> STATUSES = Set.of("open", "in_progress", "resolved", "closed");
    private static final Set<String> TYPES = Set.of("general", "change_request", "nonconformity");
    private static final Set<String> PRIORITIES = Set.of("P0", "P1", "P2", "P3");

    private final PmIssueRepository issueRepository;
    private final PmPermissionChecker permission;
    private final PmActivityRecorder activityRecorder;
    private final PmRecycleRecorder recycleRecorder;
    private final PmNoticeSender noticeSender;
    private final PmBizSeqAllocator bizSeq;

    public IPage<PmIssue> page(Integer pageNum, Integer pageSize, Long projectId, String status, String priority) {
        if (projectId == null) {
            throw new ServiceException("projectId 不能为空");
        }
        permission.requireView(projectId);
        int pn = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int ps = pageSize == null || pageSize < 1 ? 10 : Math.min(pageSize, MAX_PAGE_SIZE);
        LambdaQueryWrapper<PmIssue> w = new LambdaQueryWrapper<>();
        // 列表排除 description 大字段，详情再取全文
        w.select(PmIssue::getId, PmIssue::getProjectId, PmIssue::getIssueCode, PmIssue::getTitle,
                PmIssue::getIssueType, PmIssue::getPriority, PmIssue::getReporterId, PmIssue::getReporterName,
                PmIssue::getOwnerId, PmIssue::getOwnerName, PmIssue::getTargetDate, PmIssue::getEscalationPath,
                PmIssue::getStatus, PmIssue::getRiskId, PmIssue::getVersion, PmIssue::getCreateTime);
        w.eq(PmIssue::getProjectId, projectId);
        w.eq(StringUtils.isNotBlank(status), PmIssue::getStatus, status);
        w.eq(StringUtils.isNotBlank(priority), PmIssue::getPriority, priority);
        w.orderByDesc(PmIssue::getCreateTime);
        return issueRepository.selectPage(new Page<>(pn, ps), w);
    }

    public PmIssue get(Long id) {
        PmIssue issue = issueRepository.selectById(id);
        if (issue == null) {
            throw new ServiceException("问题不存在或已被删除");
        }
        permission.requireView(issue.getProjectId());
        return issue;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long insert(PmIssue entity) {
        if (entity.getProjectId() == null) {
            throw new ServiceException("projectId 不能为空");
        }
        if (StringUtils.isBlank(entity.getTitle())) {
            throw new ServiceException("问题标题不能为空");
        }
        if (entity.getTargetDate() == null) {
            throw new ServiceException("目标解决日期不能为空");
        }
        permission.requireWritable(entity.getProjectId());
        permission.require(entity.getProjectId(), "issue:create");
        String issueType = StringUtils.isBlank(entity.getIssueType()) ? "general" : entity.getIssueType();
        if (!TYPES.contains(issueType)) {
            throw new ServiceException("问题类型只能是 general/change_request/nonconformity");
        }
        String priority = StringUtils.isBlank(entity.getPriority()) ? "P2" : entity.getPriority();
        if (!PRIORITIES.contains(priority)) {
            throw new ServiceException("优先级只能是 P0/P1/P2/P3");
        }
        String status = StringUtils.isBlank(entity.getStatus()) ? "open" : entity.getStatus();
        if (!STATUSES.contains(status)) {
            throw new ServiceException("问题状态只能是 open/in_progress/resolved/closed");
        }
        entity.setIssueCode(bizSeq.nextCode(entity.getProjectId(), PmBizSeqAllocator.Kind.ISSUE));
        entity.setIssueType(issueType);
        entity.setPriority(priority);
        entity.setStatus(status);
        if (entity.getReporterId() == null) {
            entity.setReporterId(LoginHelper.getUserId());
            entity.setReporterName(LoginHelper.getNickName());
        }
        if (entity.getOwnerId() == null) {
            entity.setOwnerId(LoginHelper.getUserId());
            entity.setOwnerName(LoginHelper.getNickName());
        }
        // riskId 只由风险 to-issue 回填，创建入参忽略
        entity.setRiskId(null);
        entity.setVersion(0);
        entity.setTenantId(LoginHelper.getTenantId());
        entity.setCreateBy(LoginHelper.getUserIdStr());
        entity.setCreateTime(LocalDateTime.now());
        entity.setDelFlag("0");
        issueRepository.insert(entity);
        activityRecorder.record(entity.getProjectId(), "issue", entity.getId(), "create", null);
        if (entity.getOwnerId() != null && !entity.getOwnerId().equals(LoginHelper.getUserId())) {
            noticeSender.send(entity.getOwnerId(), entity.getProjectId(), "issue_assign", "问题已指派给你",
                    entity.getIssueCode() + " " + entity.getTitle(), "issue", entity.getId());
        }
        return entity.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public Integer update(PmIssue entity) {
        PmIssue existing = issueRepository.selectById(entity.getId());
        if (existing == null) {
            throw new ServiceException("问题不存在或已被删除");
        }
        permission.requireWritable(existing.getProjectId());
        permission.require(existing.getProjectId(), "issue:edit");
        if (entity.getIssueType() != null && !TYPES.contains(entity.getIssueType())) {
            throw new ServiceException("问题类型只能是 general/change_request/nonconformity");
        }
        if (entity.getPriority() != null && !PRIORITIES.contains(entity.getPriority())) {
            throw new ServiceException("优先级只能是 P0/P1/P2/P3");
        }
        if (entity.getStatus() != null && !STATUSES.contains(entity.getStatus())) {
            throw new ServiceException("问题状态只能是 open/in_progress/resolved/closed");
        }
        PmIssue patch = new PmIssue();
        patch.setId(existing.getId());
        patch.setTitle(entity.getTitle());
        patch.setDescription(entity.getDescription());
        patch.setIssueType(entity.getIssueType());
        patch.setPriority(entity.getPriority());
        patch.setOwnerId(entity.getOwnerId());
        patch.setOwnerName(entity.getOwnerName());
        patch.setTargetDate(entity.getTargetDate());
        patch.setEscalationPath(entity.getEscalationPath());
        patch.setStatus(entity.getStatus());
        patch.setUpdateBy(LoginHelper.getUserIdStr());
        patch.setUpdateTime(LocalDateTime.now());
        List<Map<String, Object>> diffs = activityRecorder.newDiffs();
        PmActivityRecorder.addIfChanged(diffs, "status", existing.getStatus(),
                entity.getStatus() != null ? entity.getStatus() : existing.getStatus());
        PmActivityRecorder.addIfChanged(diffs, "priority", existing.getPriority(),
                entity.getPriority() != null ? entity.getPriority() : existing.getPriority());
        PmActivityRecorder.addIfChanged(diffs, "ownerId", existing.getOwnerId(),
                entity.getOwnerId() != null ? entity.getOwnerId() : existing.getOwnerId());
        PmActivityRecorder.addIfChanged(diffs, "targetDate", existing.getTargetDate(),
                entity.getTargetDate() != null ? entity.getTargetDate() : existing.getTargetDate());
        int rows = issueRepository.updateWithVersion(patch, entity.getVersion());
        if (rows == 0) {
            throw new ServiceException(entity.getVersion() != null ? "问题已被其他人修改，请刷新后重试" : "问题不存在或已被删除",
                    entity.getVersion() != null ? 409 : 500);
        }
        activityRecorder.record(existing.getProjectId(), "issue", existing.getId(), "update", diffs);
        return (existing.getVersion() == null ? 0 : existing.getVersion()) + 1;
    }

    /** 手动升级：通知项目负责人 + 上一级（发起人），状态不变，只留痕 */
    @Transactional(rollbackFor = Exception.class)
    public void escalate(Long id, String escalationPath) {
        PmIssue issue = issueRepository.selectById(id);
        if (issue == null) {
            throw new ServiceException("问题不存在或已被删除");
        }
        permission.requireWritable(issue.getProjectId());
        permission.require(issue.getProjectId(), "issue:edit");
        PmProject project = permission.requireProject(issue.getProjectId());
        List<Map<String, Object>> diffs = activityRecorder.newDiffs();
        if (StringUtils.isNotBlank(escalationPath)) {
            if (escalationPath.length() > 200) {
                throw new ServiceException("升级路径最多 200 个字符");
            }
            PmIssue patch = new PmIssue();
            patch.setId(issue.getId());
            patch.setEscalationPath(escalationPath);
            patch.setUpdateBy(LoginHelper.getUserIdStr());
            patch.setUpdateTime(LocalDateTime.now());
            int rows = issueRepository.updateWithVersion(patch, issue.getVersion());
            if (rows == 0) {
                throw new ServiceException("问题已被其他人修改，请刷新后重试", 409);
            }
            PmActivityRecorder.addIfChanged(diffs, "escalationPath", issue.getEscalationPath(), escalationPath);
        }
        activityRecorder.record(issue.getProjectId(), "issue", issue.getId(), "escalate", diffs);
        String path = StringUtils.isNotBlank(escalationPath) ? escalationPath : issue.getEscalationPath();
        String content = issue.getIssueCode() + " " + issue.getTitle() + " 已升级"
                + (StringUtils.isBlank(path) ? "" : "，升级路径：" + path);
        // 负责人 + 上一级（发起人）去重发送，避免同一人收两条
        Set<Long> receivers = new LinkedHashSet<>();
        if (project.getManagerId() != null) {
            receivers.add(project.getManagerId());
        }
        if (project.getSponsorId() != null) {
            receivers.add(project.getSponsorId());
        }
        for (Long receiver : receivers) {
            noticeSender.send(receiver, issue.getProjectId(), "issue_escalate", "问题升级通知",
                    content, "issue", issue.getId());
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的问题");
        }
        List<PmIssue> issues = issueRepository.selectByIds(ids);
        for (PmIssue issue : issues) {
            permission.requireWritable(issue.getProjectId());
            permission.require(issue.getProjectId(), "issue:delete");
        }
        issueRepository.deleteByIds(ids);
        for (PmIssue issue : issues) {
            recycleRecorder.record(issue.getProjectId(), "issue", issue.getId(), issue.getTitle(),
                    Map.of("pm_issue", List.of(issue.getId())));
            activityRecorder.record(issue.getProjectId(), "issue", issue.getId(), "delete", null);
        }
    }
}