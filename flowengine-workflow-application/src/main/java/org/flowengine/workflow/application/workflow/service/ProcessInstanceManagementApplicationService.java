package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.converter.WorkflowPOConverter;
import org.flowengine.workflow.application.workflow.dto.*;
import org.flowengine.workflow.application.workflow.vo.InstInfoVO;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.model.instance.ProcessInstance;
import org.flowengine.workflow.domain.model.workflow.Draft;
import org.flowengine.workflow.domain.repository.DraftRepository;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.repository.ProcessInstanceRepository;
import org.flowengine.workflow.domain.service.IProcessInstanceManagementDomainService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 流程实例生命周期管理应用服务
 * 负责用例编排、事件边界、跨领域协作
 * 按照DDD架构，调用域服务完成核心业务逻辑
 *
 */
@Service
@RequiredArgsConstructor
public class ProcessInstanceManagementApplicationService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ProcessInstanceManagementApplicationService.class);

    private final InstInfoRepository instInfoRepository;
    private final DraftRepository draftRepository;
    private final IProcessInstanceManagementDomainService managementDomainService;
    private final ProcessInstanceRepository processInstanceRepository;
    // 20261130-chenweihua：软删除统一走生命周期服务，避免这份兼容实现再写错 delete_status 或漏挂引擎
    private final ProcessInstanceLifecycleService processInstanceLifecycleService;

    /**
     * 物理删除流程实例
     * 对应系统：/process/deleteProcessInst
     *
     * @param instId 流程实例ID
     * @param reason 删除原因
     * @return 是否删除成功
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteProcessInst(String instId, String reason) {
        log.info("应用服务-物理删除流程实例: instId={}, reason={}", instId, reason);
        
        // 使用域服务进行操作
        boolean success = managementDomainService.executePhysicalDeletion(instId);
        
        if (success) {
            log.info("物理删除流程实例成功: instId={}", instId);
        }
        
        return success;
    }

    /**
     * 恢复已删除的流程实例
     * 对应系统：/process/restoreProcessInst
     *
     * @param instId 流程实例ID
     * @return 是否恢复成功
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean restoreProcessInst(String instId) {
        log.info("应用服务-恢复流程实例: instId={}", instId);
        
        boolean success = managementDomainService.executeRestoration(instId);
        
        if (success) {
            log.info("恢复流程实例成功: instId={}", instId);
        }
        
        return success;
    }

    /**
     * 逻辑删除流程实例
     * 对应系统：/process/deleteLogic
     *
     * @param instId 流程实例ID
     * @param reason 删除原因
     * @return 是否删除成功
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteLogic(String instId, String reason) {
        log.info("应用服务-逻辑删除流程实例: instId={}, reason={}", instId, reason);

        // 20261130-chenweihua：原实现调 executeLogicalDeletion(instId, 2)，
        // 既写错 delete_status（前端只认 1），也不挂起引擎。
        // 统一委托生命周期服务：按 businessKey 反查 procInstId、挂起引擎、写 delete_status=1。
        processInstanceLifecycleService.deleteProcessInst(instId, reason, null);
        return true;
    }

    /**
     * 停止/终止流程实例
     * 对应系统：/process/stopProcessInst
     *
     * @param instId 流程实例ID
     * @param stepId 步骤ID（可选）
     * @param reason 终止原因
     * @return 是否终止成功
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean stopProcessInst(String instId, String stepId, String reason) {
        log.info("应用服务-终止流程实例: instId={}, stepId={}, reason={}", instId, stepId, reason);
        
        boolean success = managementDomainService.executeTermination(instId, reason);
        
        if (success) {
            log.info("终止流程实例成功: instId={}", instId);
        }
        
        return success;
    }

    /**
     * 保存草稿
     * 对应系统：/process/saveDraftCallback
     *
     * @param request 草稿保存请求
     * @return 草稿ID
     */
    @Transactional(rollbackFor = Exception.class)
    public String saveDraftCallback(DraftSaveRequest request) {
        log.info("应用服务-保存草稿: procKey={}, starter={}", request.getProcKey(), request.getStarter());

        String draftId;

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
                log.info("更新草稿成功: draftId={}", draftId);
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
                log.info("更新已有草稿成功: draftId={}", draftId);
            } else {
                draftId = createNewDraft(request);
            }
        }

        return draftId;
    }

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
        log.info("创建新草稿成功: draftId={}", draftId);

        return draftId;
    }

    /**
     * 获取草稿
     *
     * @param draftId 草稿ID
     * @return 草稿信息
     */
    public DraftDTO getDraft(String draftId) {
        log.info("应用服务-获取草稿: draftId={}", draftId);

        Draft po = draftRepository.findById(draftId).orElse(null);
        if (po == null) {
            return null;
        }

        return convertToDraftDTO(po);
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
     * 获取用户的草稿列表
     *
     * @param starter 发起人
     * @return 草稿列表
     */
    public List<DraftDTO> getDraftsByStarter(String starter) {
        log.info("应用服务-获取用户草稿列表: starter={}", starter);

        List<Draft> drafts = draftRepository.findByStarter(starter);

        return drafts.stream()
                .map(this::convertToDraftDTO)
                .collect(Collectors.toList());
    }

    /**
     * 删除草稿
     *
     * @param draftId 草稿ID
     * @return 是否删除成功
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteDraft(String draftId) {
        log.info("应用服务-删除草稿: draftId={}", draftId);

        Draft draft = draftRepository.findById(draftId).orElse(null);
        if (draft == null) {
            return false;
        }

        draft.setDelFlag(1);
        draft.setUpdateTime(LocalDateTime.now());
        draftRepository.update(draft);

        log.info("删除草稿成功: draftId={}", draftId);
        return true;
    }

    /**
     * 获取流程实例选择器数据
     * 对应系统：/process/getSelectorDataInstList
     *
     * @param keyword 关键字搜索
     * @param procKey 流程定义Key
     * @param status 状态
     * @param page 页码
     * @param size 每页数量
     * @return 选择器数据列表
     */
    public List<InstanceSelectorDTO> getSelectorDataInstList(String keyword, String procKey,
                                                            Integer status, int page, int size) {
        log.info("应用服务-获取实例选择器数据: keyword={}, procKey={}, status={}, page={}, size={}",
                keyword, procKey, status, page, size);

        // 20261212-chenweihua：AD-002 第三批——选择器条件（delete_status=0 + procKey/status 等值
        // + keyword 三字段 OR + startime 倒序 + 分页）收敛进 InstInfoRepository.findSelectorPage，
        // Wrapper/PO 不再出 infrastructure，查询口径逐字不变。
        List<InstInfo> list = instInfoRepository.findSelectorPage(keyword, procKey, status, page, size);

        return list.stream()
                .map(this::convertToSelectorDTO)
                .collect(Collectors.toList());
    }

    private InstanceSelectorDTO convertToSelectorDTO(InstInfo po) {
        return new InstanceSelectorDTO(
                po.getInstId(),
                po.getName(),
                po.getProcessName(),
                po.getSn(),
                po.getStarter(),
                null, // starterName
                po.getStartime() != null ? po.getStartime().toString() : null,
                po.getCurrentStepName(),
                po.getStatus(),
                getStatusName(po.getStatus()),
                po.getUrgency(),
                getUrgencyName(po.getUrgency()),
                po.getBusinessType(),
                po.getBusinessKey()
        );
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
            case "very_urgent", "非常重要紧急", "加急" -> "非常紧急";
            default -> "普通";
        };
    }

    /**
     * 获取我的相关实例列表
     * 对应系统：/process/getMyRelateInstList
     *
     * @param userId 用户ID
     * @param keyword 关键字搜索
     * @param page 页码
     * @param size 每页数量
     * @return 相关实例列表
     */
    public List<InstInfoVO> getMyRelateInstList(String userId, String keyword, int page, int size) {
        log.info("应用服务-获取我的相关实例: userId={}, keyword={}, page={}, size={}", userId, keyword, page, size);

        List<String> instanceIds = managementDomainService.getMyRelatedInstanceIds(userId, keyword, null, page, size);
        if (instanceIds == null || instanceIds.isEmpty()) {
            return Collections.emptyList();
        }
        List<InstInfo> instInfoList = new java.util.ArrayList<>();
        for (String id : instanceIds) {
            instInfoRepository.findByInstId(id).ifPresent(instInfoList::add);
        }
        return WorkflowPOConverter.INSTANCE.toInstInfoVOListFromInstInfo(instInfoList);
    }

    /**
     * 获取流程实例Profile概要信息
     * 对应系统：/process/inst/profile
     *
     * @param procId 流程定义ID
     * @param instId 流程实例ID
     * @param stepId 步骤ID
     * @param taskId 任务ID
     * @return Profile信息
     */
    public Map<String, Object> getProfile(String procId, String instId, String stepId, String taskId) {
        log.info("应用服务-获取流程Profile: procId={}, instId={}, stepId={}, taskId={}", procId, instId, stepId, taskId);
        
        // 使用域服务获取Profile
        return managementDomainService.getProfileSummary(procId, instId, stepId, taskId);
    }

    /**
     * 更新流程实例工作名称
     * 对应系统：/process/updateProcInstWorkName
     *
     * @param instId 流程实例ID
     * @param workName 新的工作名称
     * @return 是否更新成功
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean updateProcInstWorkName(String instId, String workName) {
        log.info("应用服务-更新工作名称: instId={}, workName={}", instId, workName);
        
        boolean success = managementDomainService.updateWorkName(instId, workName);
        
        if (success) {
            log.info("更新工作名称成功: instId={}, workName={}", instId, workName);
        }
        
        return success;
    }

    /**
     * 验证流程实例操作
     *
     * @param instId 流程实例ID
     * @param requiredStatus 所需状态
     * @return 验证结果
     */
    public IProcessInstanceManagementDomainService.ValidationResult validateOperation(String instId, int... requiredStatus) {
        return managementDomainService.validateOperation(instId, requiredStatus);
    }
}
