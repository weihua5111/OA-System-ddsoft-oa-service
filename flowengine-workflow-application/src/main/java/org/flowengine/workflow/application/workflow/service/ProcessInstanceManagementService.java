package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.dto.DraftDTO;
import org.flowengine.workflow.application.workflow.dto.DraftSaveRequest;
import org.flowengine.workflow.application.workflow.dto.InstanceSelectorDTO;
import org.flowengine.workflow.application.workflow.dto.ProcessInstanceVO;
import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.model.workflow.Draft;
import org.flowengine.workflow.domain.repository.DraftRepository;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 流程实例生命周期管理服务
 * 提供实例的删除、恢复、终止、草案管理等生命周期操作
 *
 */
@Service
@RequiredArgsConstructor
public class ProcessInstanceManagementService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ProcessInstanceManagementService.class);

    private final InstInfoRepository instInfoRepository;
    private final DraftRepository draftRepository;
    private final FlowableEngineGateway flowableEngineGateway;
    // 20261130-chenweihua：软删除统一走生命周期服务，避免这份兼容实现再写错 delete_status 或漏挂引擎
    private final ProcessInstanceLifecycleService processInstanceLifecycleService;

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

        InstInfo po = instInfoRepository.findByInstId(instId).orElse(null);
        if (po == null) {
            throw new WorkflowBusinessException("流程实例不存在 " + instId);
        }

        try {
            flowableEngineGateway.deleteProcessInstance(instId, reason != null ? reason : "管理员删除");
        } catch (Exception e) {
            log.warn("删除Flowable流程实例失败（非关键）, instId={}", instId, e);
        }

        // AD-002 第十三批：原 LambdaQueryWrapper(eq inst_id) + instInfoMapper.delete 逐字平移到
        // InstInfoRepositoryAdapter.deleteByInstId，application 层不再出现 MP Wrapper；
        // 刻意不复用 physicalDeleteByInstId（裸 SQL 物理删除，属「彻底删除」链路专用口径）。
        int deleted = instInfoRepository.deleteByInstId(instId);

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

        InstInfo po = instInfoRepository.findByInstId(instId).orElse(null);
        if (po == null) {
            throw new WorkflowBusinessException("流程实例不存在 " + instId);
        }

        if (po.getDeleteStatus() == 0) {
            log.info("流程实例未删除，无需恢复: instId={}", instId);
            return true;
        }

        po.setDeleteStatus(0);
        po.setUpdateTime(LocalDateTime.now());

        // 整行读改写全字段平移：领域模型与 InstInfoPO 持久化列差分=0
        // （starterName 为 @TableField(exist=false) 瞬态列、本链路不读不写，不参与 SQL）。
        int updated = instInfoRepository.updateById(po);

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

        // 20261130-chenweihua：原实现写 delete_status=2（前端只认 1）且不碰引擎，
        // 一旦这条兼容接口被启用，就会出现「列表还看得见 + 引擎还在跑」的分裂状态。
        // 统一委托生命周期服务：写 delete_status=1 并按 businessKey 反查挂起引擎实例。
        processInstanceLifecycleService.deleteProcessInst(instId, reason, null);
        return true;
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

        InstInfo po = instInfoRepository.findByInstId(instId).orElse(null);
        if (po == null) {
            throw new WorkflowBusinessException("流程实例不存在 " + instId);
        }

        try {
            flowableEngineGateway.deleteProcessInstance(instId, reason != null ? reason : "管理员终止");
        } catch (Exception e) {
            log.warn("终止Flowable流程实例失败: instId={}", instId, e);
        }

        po.setStatus(9);
        po.setUpdateTime(LocalDateTime.now());

        int updated = instInfoRepository.updateById(po);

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
                Draft existing = draftRepository.findById(request.getDraftId()).orElse(null);
                if (existing != null) {
                    existing.setTitle(request.getTitle());
                    existing.setFormData(request.getFormData());
                    existing.setUrgency(request.getUrgency());
                    existing.setExtendData(request.getExtendData());
                    existing.setUpdateTime(LocalDateTime.now());
                    draftRepository.update(existing);
                    draftId = existing.getDraftId();
                    log.info("更新草案成功: draftId={}", draftId);
                } else {
                    draftId = createNewDraft(request);
                }
            } else {
                Draft existingByProcKey = draftRepository.findByProcKeyAndStarter(
                        request.getProcKey(), request.getStarter()).orElse(null);
                if (existingByProcKey != null) {
                    existingByProcKey.setTitle(request.getTitle());
                    existingByProcKey.setFormData(request.getFormData());
                    existingByProcKey.setUrgency(request.getUrgency());
                    existingByProcKey.setExtendData(request.getExtendData());
                    existingByProcKey.setUpdateTime(LocalDateTime.now());
                    draftRepository.update(existingByProcKey);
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
     * 创建新草稿（表不存在时会抛异常，由调用方 catch 并降级处理）。
     */
    private String createNewDraft(DraftSaveRequest request) {
        String draftId = UUID.randomUUID().toString().replace("-", "");

        Draft draft = Draft.builder()
                .draftId(draftId)
                .procKey(request.getProcKey())
                .procId(request.getProcId())
                .title(request.getTitle())
                .formData(request.getFormData())
                .starter(request.getStarter())
                .urgency(request.getUrgency())
                .businessType(request.getBusinessType())
                .businessKey(request.getBusinessKey())
                .extendData(request.getExtendData())
                .createTime(LocalDateTime.now())
                .updateTime(LocalDateTime.now())
                .delFlag(0)
                .build();

        draftRepository.save(draft);
        log.info("创建新草案成功: draftId={}", draftId);

        return draftId;
    }

    /**
     * 获取草案（降级版本：fe_wf_draft 表不存在时返回 null，不抛异常）。
     */
    public DraftDTO getDraft(String draftId) {
        log.info("获取草案: draftId={}", draftId);

        try {
            Draft po = draftRepository.findById(draftId).orElse(null);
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
            List<Draft> drafts = draftRepository.findByStarter(starter);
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

        Draft draft = draftRepository.findById(draftId).orElse(null);
        if (draft == null) {
            return false;
        }

        draft.setDelFlag(1);
        draft.setUpdateTime(LocalDateTime.now());
        draftRepository.update(draft);

        log.info("删除草案成功: draftId={}", draftId);
        return true;
    }

    private DraftDTO convertToDraftDTO(Draft po) {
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

        // AD-002 第十三批：Wrapper/Page 逐字平移至 InstInfoRepositoryAdapter.findSelectorPage
        // （第三批为 ProcessInstanceManagementApplicationService 建的同口径端口，两个调用点
        // 共用同一 Wrapper 定义，此处不再重复直拼）。原实现的 offset 局部变量未被 SQL 使用，随平移移除。
        List<InstInfo> list = instInfoRepository.findSelectorPage(keyword, procKey, status, page, size);

        return list.stream()
                .map(this::convertToSelectorDTO)
                .collect(Collectors.toList());
    }

    private InstanceSelectorDTO convertToSelectorDTO(InstInfo po) {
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
    public List<InstInfo> getMyRelateInstList(String userId, String keyword, int page, int size) {
        log.info("获取我的相关实例: userId={}, keyword={}, page={}, size={}", userId, keyword, page, size);

        // AD-002 第十三批：Wrapper（含同人重复双条件的历史写法）与 Page 逐字平移至
        // InstInfoRepositoryAdapter.findMyRelatePage；出参由 InstInfoPO 收敛为领域模型
        // InstInfo（持久化列差分=0）。原实现的 offset 局部变量未被 SQL 使用，随平移移除。
        return instInfoRepository.findMyRelatePage(userId, keyword, page, size);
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
            InstInfo po = instInfoRepository.findByInstId(instId).orElse(null);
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
                Map<String, Object> variables = flowableEngineGateway.getTaskVariables(taskId);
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

        InstInfo po = instInfoRepository.findByInstId(instId).orElse(null);
        if (po == null) {
            throw new WorkflowBusinessException("流程实例不存在 " + instId);
        }

        po.setName(workName);
        po.setUpdateTime(LocalDateTime.now());

        int updated = instInfoRepository.updateById(po);

        if (updated > 0) {
            log.info("更新工作名称成功: instId={}, workName={}", instId, workName);
            return true;
        } else {
            log.warn("更新工作名称失败: instId={}", instId);
            return false;
        }
    }
}
