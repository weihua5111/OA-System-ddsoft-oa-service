package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.dto.DraftDTO;
import org.flowengine.workflow.application.workflow.dto.DraftSaveRequest;
import org.flowengine.workflow.application.workflow.dto.InstanceSelectorDTO;
import org.flowengine.workflow.application.workflow.dto.ProcessInstanceVO;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.flowengine.workflow.infrastructure.workflow.mapper.DraftMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.DraftPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 流程实例生命周期管理服务
 * 提供实例的删除、恢复、终止、草案管理等生命周期操作
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
public class ProcessInstanceManagementService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ProcessInstanceManagementService.class);

    private final InstInfoMapper instInfoMapper;
    private final DraftMapper draftMapper;
    private final FlowableEngineService flowableEngineService;

    /**
     * 物理删除流程实例
     * 对应oa-jees…系统 /process/deleteProcessInst
     * @param instId 流程实例ID
     * @param reason 删除原因
     * @return 是否删除成功
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteProcessInst(String instId, String reason) {
        log.info("物理删除流程实例: instId={}, reason={}", instId, reason);

        InstInfoPO po = instInfoMapper.selectByInstId(instId);
        if (po == null) {
            throw new WorkflowBusinessException("流程实例不存在 " + instId);
        }

        try {
            flowableEngineService.deleteProcessInstance(instId, reason != null ? reason : "管理员删除");
        } catch (Exception e) {
            log.warn("删除Flowable流程实例失败（非关键）, instId={}", instId, e);
        }

        int deleted = instInfoMapper.delete(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<InstInfoPO>()
                        .eq(InstInfoPO::getInstId, instId)
        );

        if (deleted > 0) {
            log.info("物理删除流程实例成功: instId={}", instId);
            return true;
        } else {
            log.warn("物理删除流程实例失败: instId={}", instId);
            return false;
        }
    }

    /**
     * 恢复已删除的流程实例
     * 对应oa-jees…系统 /process/restoreProcessInst
     * @param instId 流程实例ID
     * @return 是否恢复成功
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean restoreProcessInst(String instId) {
        log.info("恢复流程实例: instId={}", instId);

        InstInfoPO po = instInfoMapper.selectByInstId(instId);
        if (po == null) {
            throw new WorkflowBusinessException("流程实例不存在 " + instId);
        }

        if (po.getDeleteStatus() == 0) {
            log.info("流程实例未删除，无需恢复: instId={}", instId);
            return true;
        }

        po.setDeleteStatus(0);
        po.setUpdateTime(LocalDateTime.now());

        int updated = instInfoMapper.updateById(po);

        if (updated > 0) {
            log.info("恢复流程实例成功: instId={}", instId);
            return true;
        } else {
            log.warn("恢复流程实例失败: instId={}", instId);
            return false;
        }
    }

    /**
     * 逻辑删除流程实例
     * 对应oa-jees…系统 /process/deleteLogic
     * @param instId 流程实例ID
     * @param reason 删除原因
     * @return 是否删除成功
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteLogic(String instId, String reason) {
        log.info("逻辑删除流程实例: instId={}, reason={}", instId, reason);

        InstInfoPO po = instInfoMapper.selectByInstId(instId);
        if (po == null) {
            throw new WorkflowBusinessException("流程实例不存在 " + instId);
        }

        po.setDeleteStatus(2);
        po.setUpdateTime(LocalDateTime.now());

        int updated = instInfoMapper.updateById(po);

        if (updated > 0) {
            log.info("逻辑删除流程实例成功: instId={}", instId);
            return true;
        } else {
            log.warn("逻辑删除流程实例失败: instId={}", instId);
            return false;
        }
    }

    /**
     * 停止/终止流程实例
     * 对应oa-jees…系统 /process/stopProcessInst
     * @param instId 流程实例ID
     * @param stepId 步骤ID（可选）
     * @param reason 终止原因
     * @return 是否终止成功
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean stopProcessInst(String instId, String stepId, String reason) {
        log.info("终止流程实例: instId={}, stepId={}, reason={}", instId, stepId, reason);

        InstInfoPO po = instInfoMapper.selectByInstId(instId);
        if (po == null) {
            throw new WorkflowBusinessException("流程实例不存在 " + instId);
        }

        try {
            flowableEngineService.deleteProcessInstance(instId, reason != null ? reason : "管理员终止");
        } catch (Exception e) {
            log.warn("终止Flowable流程实例失败: instId={}", instId, e);
        }

        po.setStatus(9);
        po.setUpdateTime(LocalDateTime.now());

        int updated = instInfoMapper.updateById(po);

        if (updated > 0) {
            log.info("终止流程实例成功: instId={}", instId);
            return true;
        } else {
            log.warn("终止流程实例失败: instId={}", instId);
            return false;
        }
    }

    /**
     * 保存草案（降级版本：fe_wf_draft 表不存在时静默跳过，不影响主流程）。
     *
     * <p>根因：fe_wf_draft 表在当前数据库中不存在，所有 DB 操作都会抛异常。
     * 草稿自动保存是辅助功能（每10秒前端调用一次），表不存在时应该静默降级，
     * 不应该导致整个流程详情页报错。
     *
     * <p>降级策略：
     * - 查询失败 → 视为"无草稿"，走新建路径（也会失败但不抛）
     * - 插入/更新失败 → 打印 warn 日志，方法正常返回 "draft-skip" 表示跳过
     *
     * @param request 草案保存请求
     * @return 草案ID（成功时）；草稿功能跳过时返回 "draft-skip"；失败时抛出异常
     */
    @Transactional(rollbackFor = Exception.class)
    public String saveDraftCallback(DraftSaveRequest request) {
        log.info("保存草案: procKey={}, starter={}", request.getProcKey(), request.getStarter());

        String draftId;

        try {
            if (request.getDraftId() != null && !request.getDraftId().isBlank()) {
                DraftPO existing = draftMapper.selectByDraftId(request.getDraftId());
                if (existing != null) {
                    existing.setTitle(request.getTitle());
                    existing.setFormData(request.getFormData());
                    existing.setUrgency(request.getUrgency());
                    existing.setExtendData(request.getExtendData());
                    existing.setUpdateTime(LocalDateTime.now());
                    draftMapper.updateById(existing);
                    draftId = existing.getDraftId();
                    log.info("更新草案成功: draftId={}", draftId);
                } else {
                    draftId = createNewDraft(request);
                }
            } else {
                DraftPO existingByProcKey = draftMapper.selectByProcKeyAndStarter(
                        request.getProcKey(), request.getStarter());
                if (existingByProcKey != null) {
                    existingByProcKey.setTitle(request.getTitle());
                    existingByProcKey.setFormData(request.getFormData());
                    existingByProcKey.setUrgency(request.getUrgency());
                    existingByProcKey.setExtendData(request.getExtendData());
                    existingByProcKey.setUpdateTime(LocalDateTime.now());
                    draftMapper.updateById(existingByProcKey);
                    draftId = existingByProcKey.getDraftId();
                    log.info("更新已有草案成功: draftId={}", draftId);
                } else {
                    draftId = createNewDraft(request);
                }
            }
        } catch (Exception e) {
            // fe_wf_draft 表不存在时，所有 DB 操作都会抛异常。
            // 草稿是辅助功能，降级为静默跳过，不阻断主流程。
            log.warn("[saveDraftCallback] 草案保存失败（表可能不存在）: procKey={}, starter={}, err={}",
                    request.getProcKey(), request.getStarter(), e.getMessage());
            return "draft-skip";
        }

        return draftId;
    }

    /**
     * 20260721-降级：创建新草稿（表不存在时会抛异常，由调用方 catch 并降级处理）。
     */
    private String createNewDraft(DraftSaveRequest request) {
        String draftId = UUID.randomUUID().toString().replace("-", "");

        DraftPO draft = new DraftPO();
        draft.setDraftId(draftId);
        draft.setProcKey(request.getProcKey());
        draft.setProcId(request.getProcId());
        draft.setTitle(request.getTitle());
        draft.setFormData(request.getFormData());
        draft.setStarter(request.getStarter());
        draft.setUrgency(request.getUrgency());
        draft.setBusinessType(request.getBusinessType());
        draft.setBusinessKey(request.getBusinessKey());
        draft.setExtendData(request.getExtendData());
        draft.setCreateTime(LocalDateTime.now());
        draft.setUpdateTime(LocalDateTime.now());
        draft.setDelFlag(0);

        draftMapper.insert(draft);
        log.info("创建新草案成功: draftId={}", draftId);

        return draftId;
    }

    /**
     * 获取草案（降级版本：fe_wf_draft 表不存在时返回 null，不抛异常）。
     */
    public DraftDTO getDraft(String draftId) {
        log.info("获取草案: draftId={}", draftId);

        try {
            DraftPO po = draftMapper.selectByDraftId(draftId);
            if (po == null) {
                return null;
            }
            return convertToDraftDTO(po);
        } catch (Exception e) {
            log.warn("[getDraft] 查询草案失败（表可能不存在）: draftId={}, err={}", draftId, e.getMessage());
            return null;
        }
    }

    /**
     * 获取用户的草案列表（降级版本：fe_wf_draft 表不存在时返回空列表，不抛异常）。
     */
    public List<DraftDTO> getDraftsByStarter(String starter) {
        log.info("获取用户草案列表: starter={}", starter);

        try {
            List<DraftPO> drafts = draftMapper.selectByStarter(starter);
            return drafts.stream().map(this::convertToDraftDTO).collect(Collectors.toList());
        } catch (Exception e) {
            log.warn("[getDraftsByStarter] 查询草案列表失败（表可能不存在）: starter={}, err={}", starter, e.getMessage());
            return List.of();
        }
    }

    /**
     * 删除草案
     * @param draftId 草案ID
     * @return 是否删除成功
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteDraft(String draftId) {
        log.info("删除草案: draftId={}", draftId);

        DraftPO draft = draftMapper.selectByDraftId(draftId);
        if (draft == null) {
            return false;
        }

        draft.setDelFlag(1);
        draft.setUpdateTime(LocalDateTime.now());
        draftMapper.updateById(draft);

        log.info("删除草案成功: draftId={}", draftId);
        return true;
    }

    private DraftDTO convertToDraftDTO(DraftPO po) {
        DraftDTO dto = new DraftDTO();
        dto.setDraftId(po.getDraftId());
        dto.setProcKey(po.getProcKey());
        dto.setProcId(po.getProcId());
        dto.setProcName(po.getProcName());
        dto.setTitle(po.getTitle());
        dto.setFormData(po.getFormData());
        dto.setStarter(po.getStarter());
        dto.setUrgency(po.getUrgency());
        dto.setBusinessType(po.getBusinessType());
        dto.setBusinessKey(po.getBusinessKey());
        dto.setExtendData(po.getExtendData());
        dto.setCreateTime(po.getCreateTime() != null ? po.getCreateTime().toString() : null);
        dto.setUpdateTime(po.getUpdateTime() != null ? po.getUpdateTime().toString() : null);
        return dto;
    }

    /**
     * 获取流程实例选择器数据
     * 对应oa-jees…系统 /process/getSelectorDataInstList
     * @param keyword 关键字搜索
     * @param procKey 流程定义Key
     * @param status 状态
     * @param page 页码
     * @param size 每页数量
     * @return 选择器数据列表
     */
    public List<InstanceSelectorDTO> getSelectorDataInstList(String keyword, String procKey,
                                                            Integer status, int page, int size) {
        log.info("获取实例选择器数据: keyword={}, procKey={}, status={}, page={}, size={}",
                keyword, procKey, status, page, size);

        var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<InstInfoPO>();
        wrapper.eq(InstInfoPO::getDeleteStatus, 0);

        if (procKey != null && !procKey.isBlank()) {
            wrapper.eq(InstInfoPO::getProcKey, procKey);
        }

        if (status != null) {
            wrapper.eq(InstInfoPO::getStatus, status);
        }

        if (keyword != null && !keyword.isBlank()) {
            wrapper.and(w -> w.like(InstInfoPO::getName, keyword)
                    .or()
                    .like(InstInfoPO::getSn, keyword)
                    .or()
                    .like(InstInfoPO::getStarter, keyword));
        }

        wrapper.orderByDesc(InstInfoPO::getStartime);

        int offset = (page - 1) * size;
        List<InstInfoPO> list = instInfoMapper.selectPage(
                new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(page, size),
                wrapper
        ).getRecords();

        return list.stream()
                .map(this::convertToSelectorDTO)
                .collect(Collectors.toList());
    }

    private InstanceSelectorDTO convertToSelectorDTO(InstInfoPO po) {
        InstanceSelectorDTO dto = new InstanceSelectorDTO();
        dto.setInstId(po.getInstId());
        dto.setName(po.getName());
        dto.setProcessName(po.getProcessName());
        dto.setSn(po.getSn());
        dto.setStarter(po.getStarter());
        dto.setStartTime(po.getStartime() != null ? po.getStartime().toString() : null);
        dto.setCurrentStepName(po.getCurrentStepName());
        dto.setStatus(po.getStatus());
        dto.setStatusName(getStatusName(po.getStatus()));
        dto.setUrgency(po.getUrgency());
        dto.setUrgencyName(getUrgencyName(po.getUrgency()));
        dto.setBusinessType(po.getBusinessType());
        dto.setBusinessKey(po.getBusinessKey());
        return dto;
    }

    private String getStatusName(Integer status) {
        if (status == null) return "未知";
        return switch (status) {
            case 1 -> "申请";
            case 2 -> "执行中";
            case 3 -> "已办结";
            case 0 -> "已撤回";
            case 9 -> "已终止";
            default -> "未知";
        };
    }

    private String getUrgencyName(String urgency) {
        if (urgency == null) return "普通";
        return switch (urgency.toLowerCase()) {
            case "urgent", "紧急" -> "紧急";
            case "very_urgent", "非常重要紧急", "加急" -> "非常重要紧急";
            default -> "普通";
        };
    }

    /**
     * 获取我的相关实例列表
     * 对应oa-jees…系统 /process/getMyRelateInstList
     * @param userId 用户ID
     * @param keyword 关键字搜索
     * @param page 页码
     * @param size 每页数量
     * @return 相关实例列表
     */
    public List<InstInfoPO> getMyRelateInstList(String userId, String keyword, int page, int size) {
        log.info("获取我的相关实例: userId={}, keyword={}, page={}, size={}", userId, keyword, page, size);

        var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<InstInfoPO>();
        wrapper.and(w -> w
                .eq(InstInfoPO::getStarter, userId)
                .or()
                .eq(InstInfoPO::getStarter, userId)
        );
        wrapper.eq(InstInfoPO::getDeleteStatus, 0);

        if (keyword != null && !keyword.isBlank()) {
            wrapper.and(w -> w.like(InstInfoPO::getName, keyword)
                    .or()
                    .like(InstInfoPO::getSn, keyword));
        }

        wrapper.orderByDesc(InstInfoPO::getStartime);

        int offset = (page - 1) * size;
        return instInfoMapper.selectPage(
                new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(page, size),
                wrapper
        ).getRecords();
    }

    /**
     * 获取流程实例Profile概要信息
     * 对应oa-jees…系统 /process/inst/profile
     * @param procId 流程定义ID
     * @param instId 流程实例ID
     * @param stepId 步骤ID
     * @param taskId 任务ID
     * @return Profile信息
     */
    public Map<String, Object> getProfile(String procId, String instId, String stepId, String taskId) {
        log.info("获取流程Profile: procId={}, instId={}, stepId={}, taskId={}", procId, instId, stepId, taskId);

        Map<String, Object> profile = new HashMap<>();
        profile.put("timestamp", System.currentTimeMillis());

        if (instId != null && !instId.isBlank()) {
            InstInfoPO po = instInfoMapper.selectByInstId(instId);
            if (po != null) {
                profile.put("instId", po.getInstId());
                profile.put("name", po.getName());
                profile.put("sn", po.getSn());
                profile.put("status", po.getStatus());
                profile.put("statusName", getStatusName(po.getStatus()));
                profile.put("urgency", po.getUrgency());
                profile.put("urgencyName", getUrgencyName(po.getUrgency()));
                profile.put("starter", po.getStarter());
                profile.put("startTime", po.getStartime());
                profile.put("currentStepId", po.getCurrentStepId());
                profile.put("currentStepName", po.getCurrentStepName());
                profile.put("procKey", po.getProcKey());
                profile.put("procId", po.getProcId());
                profile.put("businessKey", po.getBusinessKey());
                profile.put("businessType", po.getBusinessType());
            }
        }

        if (procId != null && !procId.isBlank()) {
            profile.put("procId", procId);
        }

        if (stepId != null && !stepId.isBlank()) {
            profile.put("stepId", stepId);
        }

        if (taskId != null && !taskId.isBlank()) {
            profile.put("taskId", taskId);
            try {
                Map<String, Object> variables = flowableEngineService.getTaskVariables(taskId);
                profile.put("variables", variables);
            } catch (Exception e) {
                log.warn("获取任务变量失败: taskId={}", taskId, e);
                profile.put("variables", new HashMap<>());
            }
        }

        return profile;
    }

    /**
     * 更新流程实例工作名称
     * 对应oa-jees…系统 /process/updateProcInstWorkName
     * @param instId 流程实例ID
     * @param workName 新的工作名称
     * @return 是否更新成功
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean updateProcInstWorkName(String instId, String workName) {
        log.info("更新工作名称: instId={}, workName={}", instId, workName);

        InstInfoPO po = instInfoMapper.selectByInstId(instId);
        if (po == null) {
            throw new WorkflowBusinessException("流程实例不存在 " + instId);
        }

        po.setName(workName);
        po.setUpdateTime(LocalDateTime.now());

        int updated = instInfoMapper.updateById(po);

        if (updated > 0) {
            log.info("更新工作名称成功: instId={}, workName={}", instId, workName);
            return true;
        } else {
            log.warn("更新工作名称失败: instId={}", instId);
            return false;
        }
    }
}
