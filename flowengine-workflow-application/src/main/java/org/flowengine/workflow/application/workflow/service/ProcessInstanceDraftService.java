package org.flowengine.workflow.application.workflow.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.dto.SaveDraftCallbackDTO;
import org.flowengine.workflow.application.workflow.dto.SaveDraftResultVO;
import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.model.instance.ProcessInstance;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.repository.ProcessInstanceRepository;
import org.flowengine.workflow.domain.repository.WorkflowModelRepository;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * 流程实例草稿服务
 * 负责流程实例草稿的保存和管理
 * 
 * 开发时间：2026-09-05
 * 作者：陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProcessInstanceDraftService {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
    
    private final ProcessInstanceRepository processInstanceRepository;
    private final FlowableEngineGateway flowableEngineGateway;
    private final InstInfoRepository instInfoRepository;
    private final ProcessOperateLogService processOperateLogService;
    private final org.flowengine.workflow.application.definition.SerialNumberApplicationService serialNumberApplicationService;
    /** 流水号配置统一以模型主键为键，需按 procKey 反查模型（AD-002 第十六批：直连 WorkflowModelMapper 换领域端口，
     *  WorkflowModelRepositoryAdapter#findByModelKey 内部即原 selectByModelKey + toDomain，口径不变） */
    private final WorkflowModelRepository workflowModelRepository;

    /**
     * 保存草稿回调
     * 
     * @param dto 草稿保存数据
     * @return 草稿保存结果
     */
    @Transactional(rollbackFor = Exception.class)
    public SaveDraftResultVO saveDraftCallback(SaveDraftCallbackDTO dto) {
        log.info("保存草稿回调: instId={}, draftDataLen={}, autoSave={}",
                dto.getInstId(),
                dto.getDraftData() == null ? 0 : dto.getDraftData().length(),
                dto.getAutoSave());

        String instId = dto.getInstId();

        // 如果没有实例ID，创建一个草稿实例
        if (instId == null || instId.isBlank()) {
            instId = createDraftInstance(dto);
        } else {
            // 更新已有草稿
            try {
                updateDraftInstance(instId, dto);
            } catch (Exception e) {
                log.warn("更新草稿实例失败（可能为已发起实例）: instId={}, error={}", instId, e.getMessage());
            }
        }

        // 保存草稿数据到流程变量
        int varsWritten = 0;
        int varsFailed = 0;
        if (dto.getDraftData() != null && !dto.getDraftData().isBlank()) {
            Map<String, Object> draftMap = parseDraftData(dto.getDraftData());
            for (Map.Entry<String, Object> entry : draftMap.entrySet()) {
                String key = entry.getKey();
                if (key == null || key.isBlank()) continue;
                boolean ok = flowableEngineGateway.setVariable(instId, "draft_" + key, entry.getValue());
                if (ok) varsWritten++; else varsFailed++;
            }
            boolean verOk = flowableEngineGateway.setVariable(instId, "_draft_version", System.currentTimeMillis());
            if (verOk) varsWritten++; else varsFailed++;
            boolean autoOk = flowableEngineGateway.setVariable(instId, "_draft_auto_save", 
                    dto.getAutoSave() != null ? dto.getAutoSave() : false);
            if (autoOk) varsWritten++; else varsFailed++;
        }

        log.info("草稿保存完成: instId={}, varsWritten={}, varsFailed={}", instId, varsWritten, varsFailed);

        // 记录操作日志
        try {
            Map<String, Object> draftMap = parseDraftData(dto.getDraftData());
            String extraData = buildDraftExtraData(dto, draftMap, varsWritten, varsFailed);
            processOperateLogService.addInstOperateLog(
                    instId, null, null,
                    dto.getAutoSave() != null && dto.getAutoSave() ? "AUTO_SAVE" : "SAVE_DRAFT",
                    dto.getUserId(),
                    dto.getUserName(),
                    "草稿保存" + (dto.getAutoSave() != null && dto.getAutoSave() ? "（自动）" : "（手动）"),
                    null, null, null,
                    extraData);
        } catch (Exception e) {
            log.warn("记录操作日志失败: instId={}, error={}", instId, e.getMessage());
        }

        // 根据实际结果返回
        if (varsFailed > 0) {
            return SaveDraftResultVO.partial(instId, varsWritten, varsFailed);
        }
        return SaveDraftResultVO.success(instId, varsWritten);
    }

    /**
     * 获取草稿数据
     * 
     * @param instId 流程实例ID
     * @return 草稿数据Map
     */
    public Map<String, Object> getDraftData(String instId) {
        log.info("获取草稿数据: instId={}", instId);

        Map<String, Object> result = new HashMap<>();
        try {
            Map<String, Object> variables = flowableEngineGateway.getVariables(instId);
            if (variables != null) {
                for (Map.Entry<String, Object> entry : variables.entrySet()) {
                    if (entry.getKey() != null && entry.getKey().startsWith("draft_") && entry.getValue() != null) {
                        String key = entry.getKey().substring(6); // 去掉 "draft_" 前缀
                        result.put(key, entry.getValue());
                    }
                }
            }
        } catch (Exception e) {
            log.error("获取草稿数据失败: instId={}", instId, e);
        }

        return result;
    }

    /**
     * 创建草稿实例
     * 
     * @param dto 草稿数据
     * @return 实例ID
     */
    private String createDraftInstance(SaveDraftCallbackDTO dto) {
        // 查询流程定义信息
        ProcessInstance processInstance = processInstanceRepository.findByProcKey(dto.getProcKey())
                .orElseThrow(() -> new WorkflowBusinessException("流程不存在 " + dto.getProcKey()));

        // 创建草稿实例记录
        InstInfo instInfo = new InstInfo();
        String draftInstId = flowableEngineGateway.generateInstId();
        instInfo.setInstId(draftInstId);
        instInfo.setName(dto.getTitle() != null ? dto.getTitle() : processInstance.getName());
        instInfo.setStarter(dto.getUserId());
        instInfo.setUrgency(normalizeUrgency(dto.getUrgency()));
        instInfo.setProcId(processInstance.getProcId());
        instInfo.setProcKey(dto.getProcKey());
        instInfo.setStatus(-1); // -1=草稿状态
        instInfo.setHoldUpStatus(0);
        instInfo.setTimeOutStatus(0);
        instInfo.setDeleteStatus(0);
        instInfo.setBusinessKey(dto.getBusinessKey());
        instInfo.setBusinessType(dto.getBusinessType());
        instInfo.setFormId(processInstance.getFormId());
        instInfo.setFrmVer(processInstance.getFrmVer());
        instInfo.setStartime(LocalDateTime.now());
        instInfo.setCreateTime(LocalDateTime.now());
        instInfo.setNum("NUM" + System.currentTimeMillis());
        // 流水号键统一为模型主键（与编号配置弹窗保存键一致、不随部署版本变化）；
        // 原取 selectByProcKey 任意旧实例行的 proc_id，键不确定导致编号配置命中混乱
        var serialModel = workflowModelRepository.findByModelKey(dto.getProcKey()).orElse(null);
        instInfo.setSn(serialNumberApplicationService.generateSerialNumber(
                serialModel != null && serialModel.getId() != null ? String.valueOf(serialModel.getId()) : processInstance.getProcId(),
                draftInstId));

        instInfoRepository.insert(instInfo);
        log.info("创建草稿实例成功: instId={}", draftInstId);

        return draftInstId;
    }

    /**
     * 更新草稿实例
     * 
     * @param instId 实例ID
     * @param dto 草稿数据
     */
    private void updateDraftInstance(String instId, SaveDraftCallbackDTO dto) {
        InstInfo po = instInfoRepository.findByInstId(instId).orElse(null);
        if (po == null) {
            throw new WorkflowBusinessException("流程实例不存在 " + instId);
        }

        // 更新草稿信息
        if (dto.getTitle() != null && !dto.getTitle().isBlank()) {
            po.setName(dto.getTitle());
        }
        if (dto.getUrgency() != null && !dto.getUrgency().isBlank()) {
            po.setUrgency(normalizeUrgency(dto.getUrgency()));
        }
        po.setUpdateTime(LocalDateTime.now());

        instInfoRepository.updateById(po);
        log.info("更新草稿实例成功: instId={}", instId);
    }

    /**
     * 解析草稿数据
     * 
     * @param draftData 草稿数据JSON
     * @return 解析后的Map
     */
    private Map<String, Object> parseDraftData(String draftData) {
        if (draftData == null || draftData.isBlank()) {
            return new HashMap<>();
        }
        try {
            return OBJECT_MAPPER.readValue(draftData, Map.class);
        } catch (Exception e) {
            throw new IllegalArgumentException("draftData 解析失败: " + e.getMessage(), e);
        }
    }

    /**
     * 构建草稿日志的额外数据
     * 
     * @param dto 草稿数据
     * @param draftMap 解析后的草稿Map
     * @param varsWritten 写入成功的变量数
     * @param varsFailed 写入失败的变量数
     * @return JSON字符串
     */
    private String buildDraftExtraData(SaveDraftCallbackDTO dto, Map<String, Object> draftMap,
                                       int varsWritten, int varsFailed) {
        Map<String, Object> extraData = new HashMap<>();
        extraData.put("procKey", dto.getProcKey() != null ? dto.getProcKey() : "");
        extraData.put("title", dto.getTitle() != null ? dto.getTitle() : "");
        extraData.put("urgency", dto.getUrgency() != null ? dto.getUrgency() : "");
        extraData.put("businessKey", dto.getBusinessKey() != null ? dto.getBusinessKey() : "");
        extraData.put("businessType", dto.getBusinessType() != null ? dto.getBusinessType() : "");
        extraData.put("autoSave", dto.getAutoSave() != null ? dto.getAutoSave() : false);
        extraData.put("varsWritten", varsWritten);
        extraData.put("varsFailed", varsFailed);

        // 表单数据摘要：截取前 2000 字符
        if (draftMap != null && !draftMap.isEmpty()) {
            try {
                String data = OBJECT_MAPPER.writeValueAsString(draftMap);
                extraData.put("draftDataLength", data.length());
                extraData.put("draftDataSummary", 
                        data.length() > 2000 ? data.substring(0, 2000) + "...(truncated)" : data);
            } catch (Exception ignored) {
                extraData.put("draftDataLength", 0);
            }
        }
        return com.alibaba.fastjson2.JSON.toJSONString(extraData);
    }

    /**
     * 标准化紧急程度
     * 
     * @param urgency 紧急程度
     * @return 标准化后的紧急程度
     */
    String normalizeUrgency(String urgency) {
        if (urgency == null || urgency.isBlank()) {
            return "general";
        }
        return switch (urgency.toLowerCase()) {
            case "urgent", "紧急" -> "urgent";
            case "very_urgent", "非常紧急", "加急" -> "very_urgent";
            default -> "general";
        };
    }
}
