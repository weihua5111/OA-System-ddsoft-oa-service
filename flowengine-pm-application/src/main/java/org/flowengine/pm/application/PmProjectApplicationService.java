package org.flowengine.pm.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.pm.application.support.PmActivityRecorder;
import org.flowengine.pm.application.support.PmConfigs;
import org.flowengine.pm.application.support.PmNoticeSender;
import org.flowengine.pm.application.support.PmPermissionChecker;
import org.flowengine.pm.domain.model.config.PmConfigModel;
import org.flowengine.pm.domain.model.entity.*;
import org.flowengine.pm.domain.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Year;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 项目/立项应用服务（20261127-chenweihua，B2 exemplar）
 * <p>
 * 立项四态门禁：必填校验在草稿→待评审跃迁；评审通过实例化阶段模板。
 * 编号结构化：类型码-年份-流水（独立字段），并发由唯一索引兜底。
 * 删除走回收站批次：级联子对象同批逻辑删，cascade_json 记录供恢复。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PmProjectApplicationService {

    private static final ObjectMapper MAPPER = new ObjectMapper().registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule()).disable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    private final PmProjectRepository projectRepository;
    private final PmProjectTypeRepository typeRepository;
    private final PmMemberRepository memberRepository;
    private final PmStageRepository stageRepository;
    private final PmTaskRepository taskRepository;
    private final PmTaskUserRepository taskUserRepository;
    private final PmTaskDepRepository taskDepRepository;
    private final PmMilestoneRepository milestoneRepository;
    private final PmIterationRepository iterationRepository;
    private final PmWorklogRepository worklogRepository;
    private final PmRiskRepository riskRepository;
    private final PmIssueRepository issueRepository;
    private final PmChangeRepository changeRepository;
    private final PmBudgetItemRepository budgetItemRepository;
    private final PmCostRecordRepository costRecordRepository;
    private final PmDocDirRepository docDirRepository;
    private final PmDocumentRepository documentRepository;
    private final PmDocVersionRepository docVersionRepository;
    private final PmCommentRepository commentRepository;
    private final PmAttachmentRepository attachmentRepository;
    private final PmViewConfigRepository viewConfigRepository;
    private final PmTagRepository tagRepository;
    private final PmRuleRepository ruleRepository;
    private final PmBaselineRepository baselineRepository;
    private final PmBaselineItemRepository baselineItemRepository;
    private final PmStakeholderRepository stakeholderRepository;
    private final PmNotificationRepository notificationRepository;
    private final PmActivityRepository activityRepository;
    private final PmRecycleRepository recycleRepository;
    private final PmPermissionChecker permission;
    private final PmActivityRecorder activityRecorder;
    private final PmNoticeSender noticeSender;

    public IPage<PmProject> page(Integer pageNum, Integer pageSize, String name, String status, String typeCode,
                                 Long programId, Long managerId) {
        int pn = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int ps = pageSize == null || pageSize < 1 ? 10 : Math.min(pageSize, 1000);
        LambdaQueryWrapper<PmProject> w = new LambdaQueryWrapper<>();
        w.select(PmProject::getId, PmProject::getProjectCode, PmProject::getProjectKey, PmProject::getName,
                PmProject::getProgramId, PmProject::getTypeCode, PmProject::getStatus, PmProject::getVisibility,
                PmProject::getPriority, PmProject::getHealth, PmProject::getManagerId, PmProject::getManagerName,
                PmProject::getSponsorName, PmProject::getPlannedStart, PmProject::getPlannedEnd, PmProject::getProgress,
                PmProject::getBudgetTotal, PmProject::getCreateTime);
        // 20261128-chenweihua：列表口径含私有项目摘要行（内容仍仅成员），保密项目零出现
        permission.applySummaryVisibility(w);
        w.like(StringUtils.isNotBlank(name), PmProject::getName, name);
        w.eq(StringUtils.isNotBlank(status), PmProject::getStatus, status);
        w.eq(StringUtils.isNotBlank(typeCode), PmProject::getTypeCode, typeCode);
        w.eq(programId != null, PmProject::getProgramId, programId);
        w.eq(managerId != null, PmProject::getManagerId, managerId);
        w.orderByDesc(PmProject::getCreateTime);
        IPage<PmProject> page = projectRepository.selectPage(new Page<>(pn, ps), w);
        // 私有项目非成员只给摘要：成本类字段不外泄（与详情/导出口径一致）
        page.getRecords().forEach(p -> {
            if (!permission.canReadContent(p)) {
                p.setBudgetTotal(null);
            }
        });
        return page;
    }

    /** 能力协商（20261128-chenweihua）：前端据此裁剪按钮，避免「全按钮可见、点击 403」 */
    public Map<String, Object> capabilities(Long id) {
        return permission.capabilities(id);
    }

    public PmProject get(Long id) {
        permission.requireView(id);
        return permission.requireProject(id);
    }

    public List<PmProject> my() {
        Long userId = LoginHelper.getUserId();
        LambdaQueryWrapper<PmMember> mw = new LambdaQueryWrapper<>();
        mw.eq(PmMember::getUserId, userId);
        List<Long> ids = memberRepository.selectList(mw).stream().map(PmMember::getProjectId).toList();
        if (ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<PmProject> w = new LambdaQueryWrapper<>();
        w.in(PmProject::getId, ids).orderByDesc(PmProject::getCreateTime);
        return projectRepository.selectList(w);
    }

    public Map<String, Object> overview(Long id) {
        PmProject p = get(id);
        List<PmTask> tasks = taskRepository.selectByProjectId(id);
        Map<String, Integer> categoryCounts = new HashMap<>(Map.of("todo", 0, "doing", 0, "done", 0, "closed", 0));
        int overdue = 0;
        LocalDate today = LocalDate.now();
        for (PmTask t : tasks) {
            categoryCounts.merge(t.getStatusCategory() == null ? "todo" : t.getStatusCategory(), 1, Integer::sum);
            if (t.getPlannedEnd() != null && t.getPlannedEnd().isBefore(today)
                    && !"done".equals(t.getStatusCategory()) && !"closed".equals(t.getStatusCategory())) {
                overdue++;
            }
        }
        LambdaQueryWrapper<PmRisk> rw = new LambdaQueryWrapper<>();
        rw.eq(PmRisk::getProjectId, id).eq(PmRisk::getStatus, "open");
        long openRisks = riskRepository.selectCount(rw);
        List<PmMilestone> milestones = milestoneRepository.selectByProjectId(id);
        List<PmMember> members = memberRepository.selectByProjectId(id);
        LambdaQueryWrapper<PmActivity> aw = new LambdaQueryWrapper<>();
        aw.eq(PmActivity::getProjectId, id).orderByDesc(PmActivity::getCreateTime).last("LIMIT 10");
        List<PmActivity> activities = activityRepository.selectList(aw);
        Map<String, Object> out = new HashMap<>();
        out.put("project", p);
        out.put("taskTotal", tasks.size());
        out.put("categoryCounts", categoryCounts);
        out.put("overdueTasks", overdue);
        out.put("openRisks", openRisks);
        out.put("milestones", milestones);
        out.put("memberCount", members.size());
        out.put("activities", activities);
        return out;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(PmProject entity) {
        if (StringUtils.isBlank(entity.getName())) {
            throw new ServiceException("项目名称不能为空");
        }
        if (entity.getTypeId() == null) {
            throw new ServiceException("请选择项目类型");
        }
        PmProjectType type = typeRepository.selectById(entity.getTypeId());
        if (type == null) {
            throw new ServiceException("项目类型不存在");
        }
        PmConfigModel config = PmConfigs.parse(type.getConfigJson());
        String typeCode = type.getTypeCode();
        String year = String.valueOf(Year.now().getValue());
        String codePrefix = typeCode + "-" + year + "-";
        long maxCode = 0;
        long maxKey = 0;
        for (PmProject old : projectRepository.selectByCodePrefixIncludeDeleted(typeCode)) {
            maxCode = Math.max(maxCode, numericSuffix(old.getProjectCode(), codePrefix));
            maxKey = Math.max(maxKey, numericSuffix(old.getProjectKey(), typeCode));
        }
        entity.setProjectCode(codePrefix + String.format("%04d", maxCode + 1));
        entity.setProjectKey(typeCode + (maxKey + 1));
        entity.setTypeCode(typeCode);
        entity.setTemplateVersion(type.getVersion());
        // 建项拷贝实例化并锁定模板版本：类型升级只影响新项目
        entity.setConfigJson(type.getConfigJson());
        entity.setStatus("draft");
        if (entity.getManagerId() == null) {
            entity.setManagerId(LoginHelper.getUserId());
            entity.setManagerName(LoginHelper.getNickName());
        }
        if (entity.getSponsorId() == null) {
            entity.setSponsorId(LoginHelper.getUserId());
            entity.setSponsorName(LoginHelper.getNickName());
        }
        entity.setVisibility(entity.getVisibility() == null ? "private" : entity.getVisibility());
        entity.setPriority(entity.getPriority() == null ? "P2" : entity.getPriority());
        entity.setHealth("green");
        entity.setHealthManual("0");
        entity.setProgress(0);
        entity.setTaskSeq(0);
        entity.setVersion(0);
        entity.setTenantId(LoginHelper.getTenantId());
        entity.setCreateBy(LoginHelper.getUserIdStr());
        entity.setCreateTime(LocalDateTime.now());
        entity.setDelFlag("0");
        projectRepository.insert(entity);

        PmMember owner = new PmMember();
        owner.setProjectId(entity.getId());
        owner.setUserId(entity.getManagerId());
        owner.setUserName(entity.getManagerName());
        owner.setRoleCode("owner");
        owner.setAllocation(100);
        owner.setJoinedAt(LocalDateTime.now());
        owner.setTenantId(LoginHelper.getTenantId());
        owner.setCreateBy(LoginHelper.getUserIdStr());
        owner.setCreateTime(LocalDateTime.now());
        owner.setDelFlag("0");
        memberRepository.insert(owner);

        activityRecorder.record(entity.getId(), "project", entity.getId(), "create", null);
        return entity.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public Integer update(PmProject entity) {
        permission.requireWritable(entity.getId());
        permission.require(entity.getId(), "project:edit");
        PmProject existing = permission.requireProject(entity.getId());
        PmProject patch = new PmProject();
        patch.setId(existing.getId());
        patch.setName(entity.getName());
        patch.setDescription(entity.getDescription());
        patch.setObjectives(entity.getObjectives());
        patch.setScope(entity.getScope());
        patch.setBusinessCase(entity.getBusinessCase());
        patch.setProgramId(entity.getProgramId());
        patch.setPlannedStart(entity.getPlannedStart());
        patch.setPlannedEnd(entity.getPlannedEnd());
        patch.setPriority(entity.getPriority());
        patch.setVisibility(entity.getVisibility());
        patch.setManagerId(entity.getManagerId());
        patch.setManagerName(entity.getManagerName());
        patch.setSponsorId(entity.getSponsorId());
        patch.setSponsorName(entity.getSponsorName());
        patch.setBudgetTotal(entity.getBudgetTotal());
        patch.setUpdateBy(LoginHelper.getUserIdStr());
        patch.setUpdateTime(LocalDateTime.now());
        List<Map<String, Object>> diffs = activityRecorder.newDiffs();
        PmActivityRecorder.addIfChanged(diffs, "name", existing.getName(), entity.getName());
        PmActivityRecorder.addIfChanged(diffs, "plannedEnd", existing.getPlannedEnd(), entity.getPlannedEnd());
        PmActivityRecorder.addIfChanged(diffs, "visibility", existing.getVisibility(), entity.getVisibility());
        int rows = projectRepository.updateWithVersion(patch, entity.getVersion());
        if (rows == 0) {
            throw new ServiceException(entity.getVersion() != null ? "项目已被其他人修改，请刷新后重试" : "项目不存在或已被删除",
                    entity.getVersion() != null ? 409 : 500);
        }
        activityRecorder.record(existing.getId(), "project", existing.getId(), "update", diffs);
        return (existing.getVersion() == null ? 0 : existing.getVersion()) + 1;
    }

    /** 草稿→待评审：必填门禁前移，校验不过不能提交 */
    @Transactional(rollbackFor = Exception.class)
    public void submitReview(Long id) {
        permission.require(id, "project:edit");
        PmProject p = permission.requireProject(id);
        if (!"draft".equals(p.getStatus()) && !"rejected".equals(p.getStatus())) {
            throw new ServiceException("只有草稿或已驳回状态可提交评审");
        }
        List<String> missing = new ArrayList<>();
        if (StringUtils.isBlank(p.getName())) {
            missing.add("项目名称");
        }
        if (p.getTypeId() == null) {
            missing.add("项目类型");
        }
        if (p.getSponsorId() == null) {
            missing.add("发起人");
        }
        if (p.getManagerId() == null) {
            missing.add("拟任负责人");
        }
        if (StringUtils.isBlank(p.getObjectives())) {
            missing.add("目标与成功标准");
        }
        if (p.getPlannedStart() == null || p.getPlannedEnd() == null) {
            missing.add("计划起止日期");
        }
        if (p.getBudgetTotal() == null || p.getBudgetTotal().signum() <= 0) {
            missing.add("概算预算");
        }
        if (!missing.isEmpty()) {
            throw new ServiceException("提交评审前必须填写：" + String.join("、", missing));
        }
        if (p.getPlannedEnd().isBefore(p.getPlannedStart())) {
            throw new ServiceException("计划结束日期不能早于开始日期");
        }
        PmProject patch = new PmProject();
        patch.setId(id);
        patch.setStatus("pending_review");
        patch.setUpdateBy(LoginHelper.getUserIdStr());
        patch.setUpdateTime(LocalDateTime.now());
        int rows = projectRepository.updateWithVersion(patch, p.getVersion());
        if (rows == 0) {
            throw new ServiceException("项目已被其他人修改，请刷新后重试", 409);
        }
        activityRecorder.record(id, "project", id, "submit_review", null);
        noticeSender.send(p.getSponsorId(), id, "project_review", "项目立项待评审",
                p.getName() + " 已提交立项评审", "project", id);
    }

    /** 评审：approved 通过并实例化阶段 / rejected 驳回 / hold 搁置（评审中） */
    @Transactional(rollbackFor = Exception.class)
    public void review(Long id, String result, String note) {
        permission.require(id, "project:review");
        PmProject p = permission.requireProject(id);
        if (!"pending_review".equals(p.getStatus()) && !"reviewing".equals(p.getStatus())) {
            throw new ServiceException("当前状态不可评审");
        }
        String next = switch (result == null ? "" : result) {
            case "approved" -> "approved";
            case "rejected" -> "rejected";
            case "hold" -> "reviewing";
            default -> throw new ServiceException("评审结论只能是 approved/rejected/hold");
        };
        if ("rejected".equals(next) && StringUtils.isBlank(note)) {
            throw new ServiceException("驳回必须填写意见");
        }
        PmProject patch = new PmProject();
        patch.setId(id);
        patch.setStatus(next);
        patch.setReviewNote(note);
        patch.setUpdateBy(LoginHelper.getUserIdStr());
        patch.setUpdateTime(LocalDateTime.now());
        int rows = projectRepository.updateWithVersion(patch, p.getVersion());
        if (rows == 0) {
            throw new ServiceException("项目已被其他人修改，请刷新后重试", 409);
        }
        if ("approved".equals(next)) {
            instantiateStages(p);
        }
        activityRecorder.record(id, "project", id, "review:" + next,
                List.of(PmActivityRecorder.diff("status", p.getStatus(), next)));
        noticeSender.send(p.getManagerId(), id, "project_review_result", "立项评审结论",
                p.getName() + " 评审结论：" + next + (note == null ? "" : "（" + note + "）"), "project", id);
    }

    private void instantiateStages(PmProject p) {
        PmConfigModel config = PmConfigs.parse(p.getConfigJson());
        if (config.getStages() == null) {
            return;
        }
        int sort = 1;
        for (PmConfigModel.StageDef def : config.getStages()) {
            PmStage s = new PmStage();
            s.setProjectId(p.getId());
            s.setName(def.getName());
            s.setSortNo(sort++);
            List<Map<String, Object>> checklist = new ArrayList<>();
            if (def.getChecklist() != null) {
                for (String item : def.getChecklist()) {
                    checklist.add(Map.of("item", item, "done", false));
                }
            }
            try {
                s.setGateChecklistJson(MAPPER.writeValueAsString(checklist));
            } catch (Exception e) {
                log.error("[PmProject] 关口清单序列化失败", e);
            }
            s.setStatus("pending");
            s.setVersion(0);
            s.setTenantId(LoginHelper.getTenantId());
            s.setCreateBy(LoginHelper.getUserIdStr());
            s.setCreateTime(LocalDateTime.now());
            s.setDelFlag("0");
            stageRepository.insert(s);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void start(Long id) {
        permission.require(id, "project:edit");
        PmProject p = permission.requireProject(id);
        if (!"approved".equals(p.getStatus())) {
            throw new ServiceException("只有已立项项目可启动");
        }
        PmProject patch = new PmProject();
        patch.setId(id);
        patch.setStatus("active");
        patch.setActualStart(LocalDate.now());
        patch.setUpdateBy(LoginHelper.getUserIdStr());
        patch.setUpdateTime(LocalDateTime.now());
        int rows = projectRepository.updateWithVersion(patch, p.getVersion());
        if (rows == 0) {
            throw new ServiceException("项目已被其他人修改，请刷新后重试", 409);
        }
        activityRecorder.record(id, "project", id, "start", null);
    }

    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long id) {
        permission.require(id, "project:edit");
        PmProject p = permission.requireProject(id);
        if (!"draft".equals(p.getStatus()) && !"pending_review".equals(p.getStatus())) {
            throw new ServiceException("只有草稿或待评审项目可取消");
        }
        PmProject patch = new PmProject();
        patch.setId(id);
        patch.setStatus("cancelled");
        patch.setUpdateBy(LoginHelper.getUserIdStr());
        patch.setUpdateTime(LocalDateTime.now());
        int rows = projectRepository.updateWithVersion(patch, p.getVersion());
        if (rows == 0) {
            throw new ServiceException("项目已被其他人修改，请刷新后重试", 409);
        }
        activityRecorder.record(id, "project", id, "cancel", null);
    }

    @Transactional(rollbackFor = Exception.class)
    public void archive(Long id, boolean unarchive) {
        permission.require(id, "project:archive");
        PmProject p = permission.requireProject(id);
        String expect = unarchive ? "archived" : "active";
        String next = unarchive ? "active" : "archived";
        if (!expect.equals(p.getStatus())) {
            throw new ServiceException(unarchive ? "只有已归档项目可取消归档" : "只有进行中项目可归档");
        }
        PmProject patch = new PmProject();
        patch.setId(id);
        patch.setStatus(next);
        if (!unarchive) {
            patch.setActualEnd(LocalDate.now());
        }
        patch.setUpdateBy(LoginHelper.getUserIdStr());
        patch.setUpdateTime(LocalDateTime.now());
        int rows = projectRepository.updateWithVersion(patch, p.getVersion());
        if (rows == 0) {
            throw new ServiceException("项目已被其他人修改，请刷新后重试", 409);
        }
        activityRecorder.record(id, "project", id, next, null);
    }

    public PmConfigModel getConfig(Long id) {
        permission.requireView(id);
        return PmConfigs.parse(permission.requireProject(id).getConfigJson());
    }

    @Transactional(rollbackFor = Exception.class)
    public Integer updateConfig(Long id, String configJson) {
        permission.require(id, "project:edit");
        PmProject p = permission.requireProject(id);
        PmConfigs.parse(configJson);
        PmProject patch = new PmProject();
        patch.setId(id);
        patch.setConfigJson(configJson);
        patch.setUpdateBy(LoginHelper.getUserIdStr());
        patch.setUpdateTime(LocalDateTime.now());
        int rows = projectRepository.updateWithVersion(patch, p.getVersion());
        if (rows == 0) {
            throw new ServiceException("项目已被其他人修改，请刷新后重试", 409);
        }
        activityRecorder.record(id, "project", id, "config_update", null);
        return p.getVersion() + 1;
    }

    /** 删除进回收站：级联子对象同批逻辑删，cascade_json 记录全部 id 供恢复 */
    @Transactional(rollbackFor = Exception.class)
    public void delete(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的项目");
        }
        for (Long id : ids) {
            permission.require(id, "project:remove");
            PmProject p = permission.requireProject(id);
            Map<String, List<Long>> cascade = new LinkedHashMap<>();
            cascade.put("pm_task", collectIds(taskRepository.selectByProjectId(id), PmTask::getId));
            List<Long> taskIds = cascade.get("pm_task");
            if (!taskIds.isEmpty()) {
                LambdaQueryWrapper<PmTaskUser> tuw = new LambdaQueryWrapper<>();
                tuw.in(PmTaskUser::getTaskId, taskIds);
                cascade.put("pm_task_user", collectIds(taskUserRepository.selectList(tuw), PmTaskUser::getId));
                taskUserRepository.deleteByIds(cascade.get("pm_task_user"));
            }
            cascade.put("pm_task_dep", collectIds(taskDepRepository.selectByProjectId(id), PmTaskDep::getId));
            cascade.put("pm_member", collectIds(memberRepository.selectByProjectId(id), PmMember::getId));
            cascade.put("pm_stage", collectIds(stageRepository.selectByProjectId(id), PmStage::getId));
            cascade.put("pm_milestone", collectIds(milestoneRepository.selectByProjectId(id), PmMilestone::getId));
            cascade.put("pm_iteration", collectIds(iterationRepository.selectByProjectId(id), PmIteration::getId));
            cascade.put("pm_worklog", collectIds(worklogRepository.selectByProjectId(id), PmWorklog::getId));
            cascade.put("pm_risk", collectIds(riskRepository.selectByProjectId(id), PmRisk::getId));
            cascade.put("pm_issue", collectIds(issueRepository.selectByProjectId(id), PmIssue::getId));
            cascade.put("pm_change", collectIds(changeRepository.selectByProjectId(id), PmChange::getId));
            cascade.put("pm_budget_item", collectIds(budgetItemRepository.selectByProjectId(id), PmBudgetItem::getId));
            cascade.put("pm_cost_record", collectIds(costRecordRepository.selectByProjectId(id), PmCostRecord::getId));
            cascade.put("pm_doc_dir", collectIds(docDirRepository.selectByProjectId(id), PmDocDir::getId));
            List<Long> docIds = collectIds(documentRepository.selectByProjectId(id), PmDocument::getId);
            cascade.put("pm_document", docIds);
            if (!docIds.isEmpty()) {
                LambdaQueryWrapper<PmDocVersion> dvw = new LambdaQueryWrapper<>();
                dvw.in(PmDocVersion::getDocumentId, docIds);
                cascade.put("pm_doc_version", collectIds(docVersionRepository.selectList(dvw), PmDocVersion::getId));
                docVersionRepository.deleteByIds(cascade.get("pm_doc_version"));
            }
            cascade.put("pm_comment", collectIds(commentRepository.selectByProjectId(id), PmComment::getId));
            cascade.put("pm_attachment", collectIds(attachmentRepository.selectByProjectId(id), PmAttachment::getId));
            cascade.put("pm_view_config", collectIds(viewConfigRepository.selectByProjectId(id), PmViewConfig::getId));
            cascade.put("pm_tag", collectIds(tagRepository.selectByProjectId(id), PmTag::getId));
            cascade.put("pm_rule", collectIds(ruleRepository.selectByProjectId(id), PmRule::getId));
            cascade.put("pm_baseline", collectIds(baselineRepository.selectByProjectId(id), PmBaseline::getId));
            cascade.put("pm_baseline_item", collectIds(baselineItemRepository.selectByProjectId(id), PmBaselineItem::getId));
            cascade.put("pm_stakeholder", collectIds(stakeholderRepository.selectByProjectId(id), PmStakeholder::getId));
            cascade.put("pm_notification", collectIds(notificationRepository.selectByProjectId(id), PmNotification::getId));
            taskRepository.deleteByIds(taskIds);
            taskDepRepository.deleteByIds(cascade.get("pm_task_dep"));
            memberRepository.deleteByIds(cascade.get("pm_member"));
            stageRepository.deleteByIds(cascade.get("pm_stage"));
            milestoneRepository.deleteByIds(cascade.get("pm_milestone"));
            iterationRepository.deleteByIds(cascade.get("pm_iteration"));
            worklogRepository.deleteByIds(cascade.get("pm_worklog"));
            riskRepository.deleteByIds(cascade.get("pm_risk"));
            issueRepository.deleteByIds(cascade.get("pm_issue"));
            changeRepository.deleteByIds(cascade.get("pm_change"));
            budgetItemRepository.deleteByIds(cascade.get("pm_budget_item"));
            costRecordRepository.deleteByIds(cascade.get("pm_cost_record"));
            docDirRepository.deleteByIds(cascade.get("pm_doc_dir"));
            documentRepository.deleteByIds(docIds);
            commentRepository.deleteByIds(cascade.get("pm_comment"));
            attachmentRepository.deleteByIds(cascade.get("pm_attachment"));
            viewConfigRepository.deleteByIds(cascade.get("pm_view_config"));
            tagRepository.deleteByIds(cascade.get("pm_tag"));
            ruleRepository.deleteByIds(cascade.get("pm_rule"));
            baselineRepository.deleteByIds(cascade.get("pm_baseline"));
            baselineItemRepository.deleteByIds(cascade.get("pm_baseline_item"));
            stakeholderRepository.deleteByIds(cascade.get("pm_stakeholder"));
            notificationRepository.deleteByIds(cascade.get("pm_notification"));
            projectRepository.deleteByIds(List.of(id));

            PmRecycle r = new PmRecycle();
            r.setProjectId(id);
            r.setTargetType("project");
            r.setTargetId(id);
            r.setTargetName(p.getName());
            try {
                r.setCascadeJson(MAPPER.writeValueAsString(cascade));
            } catch (Exception e) {
                log.error("[PmProject] 级联清单序列化失败", e);
            }
            r.setDeletedBy(LoginHelper.getUserId());
            r.setDeletedName(LoginHelper.getNickName());
            r.setDeletedAt(LocalDateTime.now());
            r.setTenantId(LoginHelper.getTenantId());
            r.setCreateTime(LocalDateTime.now());
            recycleRepository.insert(r);
            activityRecorder.record(id, "project", id, "delete", null);
        }
    }

    /** 编号尾部数字；非数字后缀按 0 处理，避免历史脏数据阻断分配 */
    private static long numericSuffix(String code, String prefix) {
        if (code == null || !code.startsWith(prefix)) {
            return 0;
        }
        String tail = code.substring(prefix.length());
        if (tail.isEmpty() || !tail.chars().allMatch(Character::isDigit)) {
            return 0;
        }
        try {
            return Long.parseLong(tail);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private <T> List<Long> collectIds(List<T> entities, java.util.function.Function<T, Long> getter) {
        return entities.stream().map(getter).toList();
    }
}