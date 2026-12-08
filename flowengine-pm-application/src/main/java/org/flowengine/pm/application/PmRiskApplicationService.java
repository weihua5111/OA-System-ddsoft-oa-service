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
import org.flowengine.pm.application.support.PmConfigs;
import org.flowengine.pm.application.support.PmNoticeSender;
import org.flowengine.pm.application.support.PmPermissionChecker;
import org.flowengine.pm.application.support.PmRuleEngine;
import org.flowengine.pm.domain.model.config.PmConfigModel;
import org.flowengine.pm.domain.model.entity.PmIssue;
import org.flowengine.pm.domain.model.entity.PmProject;
import org.flowengine.pm.domain.model.entity.PmRisk;
import org.flowengine.pm.domain.model.entity.PmTask;
import org.flowengine.pm.domain.repository.PmIssueRepository;
import org.flowengine.pm.domain.repository.PmRiskRepository;
import org.flowengine.pm.domain.repository.PmTaskRepository;
import org.flowengine.pm.domain.service.RiskMatrix;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 风险登记册应用服务（，契约 05 §13）
 * <p>
 * score/level 一律由 RiskMatrix 按项目 config.riskThresholds 计算，入参传值忽略——
 * 评分口径必须全项目统一，不允许手填绕过矩阵。红色风险强制挂应对任务。
 */
@Service
@RequiredArgsConstructor
public class PmRiskApplicationService {

    private static final int MAX_PAGE_SIZE = 1000;
    private static final Set<String> STATUSES = Set.of("open", "closed", "occurred");
    /** 转问题标题截取长度（pm_issue.title varchar(300)，取短标题便于列表展示） */
    private static final int ISSUE_TITLE_MAX = 100;

    private final PmRiskRepository riskRepository;
    private final PmIssueRepository issueRepository;
    private final PmTaskRepository taskRepository;
    private final PmPermissionChecker permission;
    private final PmActivityRecorder activityRecorder;
    private final PmRecycleRecorder recycleRecorder;
    private final PmRuleEngine ruleEngine;
    private final PmNoticeSender noticeSender;
    private final PmBizSeqAllocator bizSeq;
    private final RiskMatrix riskMatrix = new RiskMatrix();

    public IPage<PmRisk> page(Integer pageNum, Integer pageSize, Long projectId, String status, String level) {
        if (projectId == null) {
            throw new ServiceException("projectId 不能为空");
        }
        permission.requireView(projectId);
        int pn = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int ps = pageSize == null || pageSize < 1 ? 10 : Math.min(pageSize, MAX_PAGE_SIZE);
        LambdaQueryWrapper<PmRisk> w = new LambdaQueryWrapper<>();
        // 风险无 title 列，description 即列表主展示字段，保留；排除触发条件长文本
        w.select(PmRisk::getId, PmRisk::getProjectId, PmRisk::getRiskCode, PmRisk::getDescription,
                PmRisk::getCategory, PmRisk::getProbability, PmRisk::getImpact, PmRisk::getScore,
                PmRisk::getLevel, PmRisk::getStrategy, PmRisk::getOwnerId, PmRisk::getOwnerName,
                PmRisk::getResponseTaskId, PmRisk::getStatus, PmRisk::getIssueId, PmRisk::getVersion,
                PmRisk::getCreateTime);
        w.eq(PmRisk::getProjectId, projectId);
        w.eq(StringUtils.isNotBlank(status), PmRisk::getStatus, status);
        w.eq(StringUtils.isNotBlank(level), PmRisk::getLevel, level);
        w.orderByDesc(PmRisk::getCreateTime);
        return riskRepository.selectPage(new Page<>(pn, ps), w);
    }

    /**
     * 20261206-chenweihua：总览「高分风险」跨项目只读聚合。
     * 按分数倒序有界扫描后逐项目过滤可见性，避免逐项目分页请求，也避免非成员读到私有/保密项目风险。
     */
    public List<PmRisk> topRed(int limit) {
        int size = Math.max(1, Math.min(limit, 20));
        int scan = Math.min(size * 5, 100);
        LambdaQueryWrapper<PmRisk> w = new LambdaQueryWrapper<>();
        w.select(PmRisk::getId, PmRisk::getProjectId, PmRisk::getRiskCode, PmRisk::getDescription,
                PmRisk::getLevel, PmRisk::getScore, PmRisk::getStatus, PmRisk::getOwnerName,
                PmRisk::getCreateTime);
        w.eq(PmRisk::getLevel, "red").eq(PmRisk::getStatus, "open")
                .orderByDesc(PmRisk::getScore).orderByDesc(PmRisk::getCreateTime)
                .last("LIMIT " + scan);
        List<PmRisk> out = new ArrayList<>();
        for (PmRisk risk : riskRepository.selectList(w)) {
            if (!permission.canReadContent(risk.getProjectId())) {
                continue;
            }
            out.add(risk);
            if (out.size() == size) {
                break;
            }
        }
        return out;
    }

    public PmRisk get(Long id) {
        PmRisk risk = riskRepository.selectById(id);
        if (risk == null) {
            throw new ServiceException("风险不存在或已被删除");
        }
        permission.requireView(risk.getProjectId());
        return risk;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long insert(PmRisk entity) {
        if (entity.getProjectId() == null) {
            throw new ServiceException("projectId 不能为空");
        }
        if (StringUtils.isBlank(entity.getDescription())) {
            throw new ServiceException("风险描述不能为空");
        }
        permission.requireWritable(entity.getProjectId());
        permission.require(entity.getProjectId(), "risk:create");
        if (entity.getProbability() == null || entity.getImpact() == null) {
            throw new ServiceException("概率与影响不能为空");
        }
        RiskMatrix.Scored scored = score(entity.getProjectId(), entity.getProbability(), entity.getImpact());
        String status = StringUtils.isBlank(entity.getStatus()) ? "open" : entity.getStatus();
        if (!STATUSES.contains(status)) {
            throw new ServiceException("风险状态只能是 open/closed/occurred");
        }
        if ("red".equals(scored.level()) && entity.getResponseTaskId() == null) {
            throw new ServiceException("红色风险必须指定应对任务");
        }
        if (entity.getResponseTaskId() != null) {
            requireTaskInProject(entity.getResponseTaskId(), entity.getProjectId());
        }
        entity.setRiskCode(bizSeq.nextCode(entity.getProjectId(), PmBizSeqAllocator.Kind.RISK));
        entity.setScore(scored.score());
        entity.setLevel(scored.level());
        entity.setStatus(status);
        if (entity.getOwnerId() == null) {
            entity.setOwnerId(LoginHelper.getUserId());
            entity.setOwnerName(LoginHelper.getNickName());
        }
        // issueId 只由 to-issue 回填，创建入参忽略
        entity.setIssueId(null);
        entity.setVersion(0);
        entity.setTenantId(LoginHelper.getTenantId());
        entity.setCreateBy(LoginHelper.getUserIdStr());
        entity.setCreateTime(LocalDateTime.now());
        entity.setDelFlag("0");
        riskRepository.insert(entity);
        activityRecorder.record(entity.getProjectId(), "risk", entity.getId(), "create", null);
        ruleEngine.fire(entity.getProjectId(), "create", "risk", entity.getId(), null, null, null, false);
        if (entity.getOwnerId() != null && !entity.getOwnerId().equals(LoginHelper.getUserId())) {
            noticeSender.send(entity.getOwnerId(), entity.getProjectId(), "risk_assign", "风险已指派给你",
                    entity.getRiskCode() + " " + entity.getDescription(), "risk", entity.getId());
        }
        return entity.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public Integer update(PmRisk entity) {
        PmRisk existing = riskRepository.selectById(entity.getId());
        if (existing == null) {
            throw new ServiceException("风险不存在或已被删除");
        }
        permission.requireWritable(existing.getProjectId());
        permission.require(existing.getProjectId(), "risk:edit");
        // 概率/影响任一变更即重算评分；入参 score/level 一律忽略
        Integer probability = entity.getProbability() != null ? entity.getProbability() : existing.getProbability();
        Integer impact = entity.getImpact() != null ? entity.getImpact() : existing.getImpact();
        if (probability == null || impact == null) {
            throw new ServiceException("概率与影响不能为空");
        }
        RiskMatrix.Scored scored = score(existing.getProjectId(), probability, impact);
        if (entity.getStatus() != null && !STATUSES.contains(entity.getStatus())) {
            throw new ServiceException("风险状态只能是 open/closed/occurred");
        }
        Long responseTaskId = entity.getResponseTaskId() != null ? entity.getResponseTaskId() : existing.getResponseTaskId();
        if ("red".equals(scored.level()) && responseTaskId == null) {
            throw new ServiceException("红色风险必须指定应对任务");
        }
        if (entity.getResponseTaskId() != null) {
            requireTaskInProject(entity.getResponseTaskId(), existing.getProjectId());
        }
        PmRisk patch = new PmRisk();
        patch.setId(existing.getId());
        patch.setDescription(entity.getDescription());
        patch.setCategory(entity.getCategory());
        patch.setProbability(entity.getProbability());
        patch.setImpact(entity.getImpact());
        patch.setScore(scored.score());
        patch.setLevel(scored.level());
        patch.setStrategy(entity.getStrategy());
        patch.setOwnerId(entity.getOwnerId());
        patch.setOwnerName(entity.getOwnerName());
        patch.setTriggerCondition(entity.getTriggerCondition());
        patch.setResponseTaskId(entity.getResponseTaskId());
        patch.setStatus(entity.getStatus());
        patch.setUpdateBy(LoginHelper.getUserIdStr());
        patch.setUpdateTime(LocalDateTime.now());
        List<Map<String, Object>> diffs = activityRecorder.newDiffs();
        PmActivityRecorder.addIfChanged(diffs, "score", existing.getScore(), scored.score());
        PmActivityRecorder.addIfChanged(diffs, "level", existing.getLevel(), scored.level());
        PmActivityRecorder.addIfChanged(diffs, "status", existing.getStatus(),
                entity.getStatus() != null ? entity.getStatus() : existing.getStatus());
        PmActivityRecorder.addIfChanged(diffs, "ownerId", existing.getOwnerId(),
                entity.getOwnerId() != null ? entity.getOwnerId() : existing.getOwnerId());
        PmActivityRecorder.addIfChanged(diffs, "responseTaskId", existing.getResponseTaskId(), responseTaskId);
        int rows = riskRepository.updateWithVersion(patch, entity.getVersion());
        if (rows == 0) {
            throw new ServiceException(entity.getVersion() != null ? "风险已被其他人修改，请刷新后重试" : "风险不存在或已被删除",
                    entity.getVersion() != null ? 409 : 500);
        }
        activityRecorder.record(existing.getProjectId(), "risk", existing.getId(), "update", diffs);
        for (java.util.Map<String, Object> d : diffs) {
            ruleEngine.fire(existing.getProjectId(), "field_change", "risk", existing.getId(),
                    (String) d.get("field"), d.get("before"), d.get("after"), false);
        }
        return (existing.getVersion() == null ? 0 : existing.getVersion()) + 1;
    }

    /** 一键转问题：风险 occurred + issueId 回填，问题 riskId 反向关联，双向可查 */
    @Transactional(rollbackFor = Exception.class)
    public Long toIssue(Long id) {
        PmRisk risk = riskRepository.selectById(id);
        if (risk == null) {
            throw new ServiceException("风险不存在或已被删除");
        }
        permission.requireWritable(risk.getProjectId());
        permission.require(risk.getProjectId(), "risk:edit");
        if (risk.getIssueId() != null) {
            throw new ServiceException("该风险已转为问题，请勿重复操作");
        }
        String title = risk.getDescription().length() > ISSUE_TITLE_MAX
                ? risk.getDescription().substring(0, ISSUE_TITLE_MAX) : risk.getDescription();
        String priority = switch (risk.getLevel() == null ? "" : risk.getLevel()) {
            case "red" -> "P0";
            case "yellow" -> "P1";
            default -> "P2";
        };
        PmIssue issue = new PmIssue();
        issue.setProjectId(risk.getProjectId());
        issue.setIssueCode(bizSeq.nextCode(risk.getProjectId(), PmBizSeqAllocator.Kind.ISSUE));
        issue.setTitle(title);
        issue.setDescription(risk.getDescription());
        issue.setIssueType("general");
        issue.setPriority(priority);
        issue.setReporterId(LoginHelper.getUserId());
        issue.setReporterName(LoginHelper.getNickName());
        issue.setOwnerId(risk.getOwnerId());
        issue.setOwnerName(risk.getOwnerName());
        issue.setStatus("open");
        issue.setRiskId(risk.getId());
        issue.setVersion(0);
        issue.setTenantId(LoginHelper.getTenantId());
        issue.setCreateBy(LoginHelper.getUserIdStr());
        issue.setCreateTime(LocalDateTime.now());
        issue.setDelFlag("0");
        issueRepository.insert(issue);

        PmRisk patch = new PmRisk();
        patch.setId(risk.getId());
        patch.setStatus("occurred");
        patch.setIssueId(issue.getId());
        patch.setUpdateBy(LoginHelper.getUserIdStr());
        patch.setUpdateTime(LocalDateTime.now());
        int rows = riskRepository.updateWithVersion(patch, risk.getVersion());
        if (rows == 0) {
            throw new ServiceException("风险已被其他人修改，请刷新后重试", 409);
        }
        activityRecorder.record(risk.getProjectId(), "issue", issue.getId(), "create", null);
        activityRecorder.record(risk.getProjectId(), "risk", risk.getId(), "to_issue",
                List.of(PmActivityRecorder.diff("status", risk.getStatus(), "occurred"),
                        PmActivityRecorder.diff("issueId", null, issue.getId())));
        noticeSender.send(risk.getOwnerId(), risk.getProjectId(), "risk_to_issue", "风险已升级为问题",
                risk.getRiskCode() + " 已转为问题 " + issue.getIssueCode() + "：" + title, "issue", issue.getId());
        return issue.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的风险");
        }
        List<PmRisk> risks = riskRepository.selectByIds(ids);
        for (PmRisk risk : risks) {
            permission.requireWritable(risk.getProjectId());
            permission.require(risk.getProjectId(), "risk:delete");
        }
        riskRepository.deleteByIds(ids);
        for (PmRisk risk : risks) {
            recycleRecorder.record(risk.getProjectId(), "risk", risk.getId(), risk.getDescription(),
                    Map.of("pm_risk", List.of(risk.getId())));
            activityRecorder.record(risk.getProjectId(), "risk", risk.getId(), "delete", null);
        }
    }

    private RiskMatrix.Scored score(Long projectId, int probability, int impact) {
        PmProject project = permission.requireProject(projectId);
        PmConfigModel config = PmConfigs.parse(project.getConfigJson());
        PmConfigModel.RiskThresholds t = config.getRiskThresholds();
        // 阈值缺省交由 RiskMatrix 兜底（15/8）
        return riskMatrix.score(probability, impact, t == null ? null : t.getRed(), t == null ? null : t.getYellow());
    }

    private void requireTaskInProject(Long taskId, Long projectId) {
        PmTask task = taskRepository.selectById(taskId);
        if (task == null || !projectId.equals(task.getProjectId())) {
            throw new ServiceException("应对任务不存在或不属于本项目");
        }
    }
}