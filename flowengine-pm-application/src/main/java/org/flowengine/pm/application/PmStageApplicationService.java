package org.flowengine.pm.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.pm.application.support.PmActivityRecorder;
import org.flowengine.pm.application.support.PmPermissionChecker;
import org.flowengine.pm.application.support.PmNoticeSender;
import org.flowengine.pm.domain.model.entity.PmProject;
import org.flowengine.pm.domain.model.entity.PmStage;
import org.flowengine.pm.domain.repository.PmProjectRepository;
import org.flowengine.pm.domain.repository.PmStageRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * 阶段与关口应用服务（20261127-chenweihua，契约 05 §6）
 * <p>
 * Stage-Gate：Go 结论要求检查项全勾；推进只认上一阶段（按 sort_no）Go，
 * 推进时补写上一阶段 actual_end 与新阶段 actual_start，项目 current_stage_id 同步指向。
 */
@Service
@RequiredArgsConstructor
public class PmStageApplicationService {

    private static final ObjectMapper MAPPER = new ObjectMapper().registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule()).disable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    private final PmStageRepository stageRepository;
    private final PmProjectRepository projectRepository;
    private final PmPermissionChecker permission;
    private final PmActivityRecorder activityRecorder;
    private final PmNoticeSender noticeSender;

    public List<PmStage> list(Long projectId) {
        permission.requireView(projectId);
        LambdaQueryWrapper<PmStage> w = new LambdaQueryWrapper<>();
        w.eq(PmStage::getProjectId, projectId).orderByAsc(PmStage::getSortNo);
        return stageRepository.selectList(w);
    }

    /** 关口评审：go/kill/hold/recycle；note 无独立列，落活动留痕 */
    @Transactional(rollbackFor = Exception.class)
    public void gate(Long id, String checklistJson, String result, String note) {
        PmStage stage = requireStage(id);
        permission.requireWritable(stage.getProjectId());
        permission.require(stage.getProjectId(), "stage:gate");
        String r = result == null ? "" : result;
        if (!"go".equals(r) && !"kill".equals(r) && !"hold".equals(r) && !"recycle".equals(r)) {
            throw new ServiceException("关口结论只能是 go/kill/hold/recycle");
        }
        String checklist = checklistJson != null ? checklistJson : stage.getGateChecklistJson();
        if (checklistJson != null) {
            requireChecklistArray(checklistJson);
        }
        // 未勾完不能给 Go：否则「未过关不许推进」的门禁形同虚设
        if ("go".equals(r) && !allChecked(checklist)) {
            throw new ServiceException("关口检查项未全部完成，不能给出 Go 结论");
        }
        PmStage patch = new PmStage();
        patch.setId(id);
        patch.setGateChecklistJson(checklistJson);
        patch.setGateResult(r);
        patch.setGateBy(LoginHelper.getUserIdStr());
        patch.setGateAt(LocalDateTime.now());
        patch.setStatus("go".equals(r) ? "passed" : "pending");
        patch.setUpdateBy(LoginHelper.getUserIdStr());
        patch.setUpdateTime(LocalDateTime.now());
        int rows = stageRepository.updateWithVersion(patch, stage.getVersion());
        if (rows == 0) {
            throw new ServiceException("阶段已被其他人修改，请刷新后重试", 409);
        }
        List<Map<String, Object>> diffs = activityRecorder.newDiffs();
        PmActivityRecorder.addIfChanged(diffs, "gateResult", stage.getGateResult(), r);
        if (StringUtils.isNotBlank(note)) {
            diffs.add(PmActivityRecorder.diff("note", null, note));
        }
        activityRecorder.record(stage.getProjectId(), "stage", id, "gate:" + r, diffs);
        PmProject p = permission.requireProject(stage.getProjectId());
        noticeSender.send(p.getManagerId(), stage.getProjectId(), "stage_gate", "阶段关口评审结论",
                "阶段「" + stage.getName() + "」关口结论：" + r + (StringUtils.isBlank(note) ? "" : "（" + note + "）"),
                "stage", id);
    }

    /** 推进到指定阶段：上一阶段（sort_no 序）关口必须 Go；首阶段无前置直接进 */
    @Transactional(rollbackFor = Exception.class)
    public void advance(Long id) {
        PmStage target = requireStage(id);
        Long projectId = target.getProjectId();
        permission.requireWritable(projectId);
        permission.require(projectId, "stage:gate");
        PmProject p = permission.requireProject(projectId);
        if (id.equals(p.getCurrentStageId())) {
            throw new ServiceException("项目已处于该阶段，无需推进");
        }
        List<PmStage> stages = stageRepository.selectByProjectId(projectId).stream()
                .sorted(Comparator.comparingInt(s -> s.getSortNo() == null ? 0 : s.getSortNo()))
                .toList();
        int index = -1;
        for (int i = 0; i < stages.size(); i++) {
            if (stages.get(i).getId().equals(id)) {
                index = i;
                break;
            }
        }
        PmStage prev = index > 0 ? stages.get(index - 1) : null;
        if (prev != null && !"go".equals(prev.getGateResult())) {
            throw new ServiceException("上一阶段「" + prev.getName() + "」关口评审未通过（Go），不能推进");
        }
        LocalDate today = LocalDate.now();
        PmProject projectPatch = new PmProject();
        projectPatch.setId(projectId);
        projectPatch.setCurrentStageId(id);
        projectPatch.setUpdateBy(LoginHelper.getUserIdStr());
        projectPatch.setUpdateTime(LocalDateTime.now());
        int rows = projectRepository.updateWithVersion(projectPatch, p.getVersion());
        if (rows == 0) {
            throw new ServiceException("项目已被其他人修改，请刷新后重试", 409);
        }
        if (prev != null && prev.getActualEnd() == null) {
            PmStage prevPatch = new PmStage();
            prevPatch.setId(prev.getId());
            prevPatch.setActualEnd(today);
            prevPatch.setUpdateBy(LoginHelper.getUserIdStr());
            prevPatch.setUpdateTime(LocalDateTime.now());
            if (stageRepository.updateWithVersion(prevPatch, prev.getVersion()) == 0) {
                throw new ServiceException("阶段已被其他人修改，请刷新后重试", 409);
            }
        }
        PmStage targetPatch = new PmStage();
        targetPatch.setId(id);
        if (target.getActualStart() == null) {
            targetPatch.setActualStart(today);
        }
        if (!"passed".equals(target.getStatus())) {
            targetPatch.setStatus("active");
        }
        targetPatch.setUpdateBy(LoginHelper.getUserIdStr());
        targetPatch.setUpdateTime(LocalDateTime.now());
        if (stageRepository.updateWithVersion(targetPatch, target.getVersion()) == 0) {
            throw new ServiceException("阶段已被其他人修改，请刷新后重试", 409);
        }
        activityRecorder.record(projectId, "stage", id, "advance",
                List.of(PmActivityRecorder.diff("currentStageId",
                        p.getCurrentStageId() == null ? null : String.valueOf(p.getCurrentStageId()),
                        String.valueOf(id))));
    }

    /** 阶段基本信息维护：关口结论/实际起止走 gate 与 advance，这里不放开 */
    @Transactional(rollbackFor = Exception.class)
    public Integer update(PmStage entity) {
        PmStage existing = requireStage(entity.getId());
        permission.requireWritable(existing.getProjectId());
        permission.require(existing.getProjectId(), "stage:gate");
        if (entity.getName() != null && StringUtils.isBlank(entity.getName())) {
            throw new ServiceException("阶段名称不能为空");
        }
        LocalDate start = entity.getPlannedStart() != null ? entity.getPlannedStart() : existing.getPlannedStart();
        LocalDate end = entity.getPlannedEnd() != null ? entity.getPlannedEnd() : existing.getPlannedEnd();
        if (start != null && end != null && end.isBefore(start)) {
            throw new ServiceException("计划结束日期不能早于开始日期");
        }
        PmStage patch = new PmStage();
        patch.setId(existing.getId());
        patch.setName(entity.getName());
        patch.setSortNo(entity.getSortNo());
        patch.setPlannedStart(entity.getPlannedStart());
        patch.setPlannedEnd(entity.getPlannedEnd());
        patch.setUpdateBy(LoginHelper.getUserIdStr());
        patch.setUpdateTime(LocalDateTime.now());
        int rows = stageRepository.updateWithVersion(patch, entity.getVersion());
        if (rows == 0) {
            throw new ServiceException(entity.getVersion() != null ? "阶段已被其他人修改，请刷新后重试" : "阶段不存在或已被删除",
                    entity.getVersion() != null ? 409 : 500);
        }
        List<Map<String, Object>> diffs = activityRecorder.newDiffs();
        if (entity.getName() != null) {
            PmActivityRecorder.addIfChanged(diffs, "name", existing.getName(), entity.getName());
        }
        if (entity.getSortNo() != null) {
            PmActivityRecorder.addIfChanged(diffs, "sortNo", existing.getSortNo(), entity.getSortNo());
        }
        if (entity.getPlannedStart() != null) {
            PmActivityRecorder.addIfChanged(diffs, "plannedStart", existing.getPlannedStart(), entity.getPlannedStart());
        }
        if (entity.getPlannedEnd() != null) {
            PmActivityRecorder.addIfChanged(diffs, "plannedEnd", existing.getPlannedEnd(), entity.getPlannedEnd());
        }
        activityRecorder.record(existing.getProjectId(), "stage", existing.getId(), "update", diffs);
        return (existing.getVersion() == null ? 0 : existing.getVersion()) + 1;
    }

    private PmStage requireStage(Long id) {
        PmStage s = stageRepository.selectById(id);
        if (s == null) {
            throw new ServiceException("阶段不存在或已被删除");
        }
        return s;
    }

    private void requireChecklistArray(String json) {
        try {
            if (!MAPPER.readTree(json).isArray()) {
                throw new ServiceException("关口检查清单必须是 JSON 数组");
            }
        } catch (ServiceException e) {
            throw e;
        } catch (Exception e) {
            throw new ServiceException("关口检查清单不是合法 JSON");
        }
    }

    private boolean allChecked(String checklistJson) {
        if (StringUtils.isBlank(checklistJson)) {
            return true;
        }
        try {
            JsonNode arr = MAPPER.readTree(checklistJson);
            if (!arr.isArray()) {
                throw new ServiceException("关口检查清单必须是 JSON 数组");
            }
            for (JsonNode item : arr) {
                if (!item.path("done").asBoolean(false)) {
                    return false;
                }
            }
            return true;
        } catch (ServiceException e) {
            throw e;
        } catch (Exception e) {
            throw new ServiceException("关口检查清单不是合法 JSON");
        }
    }
}