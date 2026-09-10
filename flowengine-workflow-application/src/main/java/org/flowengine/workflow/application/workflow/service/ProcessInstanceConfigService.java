package org.flowengine.workflow.application.workflow.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.dto.ProcessInstanceProfileVO;
import org.flowengine.workflow.domain.model.definition.StepSetting;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.repository.StepSettingRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.FlowButtonConfigMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * 流程实例配置服务
 * 负责流程实例的配置管理，包括表单配置、按钮配置、步骤配置等
 * 
 * 开发时间：2026-09-05
 * 作者：chenweihua
 * 更新：2026-09-05 改造为使用 InstInfoRepository 替代 InstInfoMapper
 * 说明：通过领域模型端口访问数据，符合DDD分层架构原则
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProcessInstanceConfigService {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
    
    private final InstInfoRepository instInfoRepository;
    private final StepSettingRepository stepSettingRepository;
    private final FlowButtonConfigMapper flowButtonConfigMapper;
    private final JdbcTemplate jdbcTemplate;
    private final org.flowengine.workflow.domain.repository.ProcessInstanceRepository processInstanceRepository;
    private final ProcessInstanceLifecycleService lifecycleService;

    /**
     * 获取流程概况
     * 
     * @param procId 流程定义ID
     * @param instId 实例ID
     * @param stepId 步骤ID
     * @param taskId 任务ID
     * @return 流程概况数据
     */
    public Map<String, Object> getProfile(String procId, String instId, String stepId, String taskId) {
        log.info("获取流程概况: procId={}, instId={}, stepId={}, taskId={}", 
                procId, instId, stepId, taskId);
        
        Map<String, Object> profile = new HashMap<>();
        profile.put("procId", procId);
        profile.put("instId", instId);
        profile.put("stepId", stepId);
        profile.put("taskId", taskId);
        profile.put("variables", new HashMap<>());
        
        if (instId != null && !instId.isBlank()) {
            InstInfo instInfo = instInfoRepository.findByInstId(instId).orElse(null);
            if (instInfo != null) {
                profile.put("name", instInfo.getName());
                profile.put("sn", instInfo.getSn());
                profile.put("status", instInfo.getStatus());
                // 开发时间：2026-09-11 作者：chenweihua — 恢复紧急程度字段映射
                profile.put("urgency", instInfo.getUrgency());
                profile.put("starter", instInfo.getStarter());
                profile.put("startime", instInfo.getCreateTime());
                
                // 填充布局配置
                enrichProfileLayoutConfig(profile, instInfo);
            } else {
                // 使用默认配置
                applyDefaultLayoutConfig(profile);
            }
        }
        
        return profile;
    }

    /**
     * 获取流程详情
     * 
     * @param procId 流程定义ID
     * @param instId 实例ID
     * @param stepId 步骤ID
     * @param taskId 任务ID
     * @return 流程详情VO
     */
    public ProcessInstanceProfileVO getProfileDetail(String procId, String instId, String stepId, String taskId, String activeStepId) {
        log.info("获取流程详情: procId={}, instId={}, stepId={}, taskId={}, activeStepId={}", 
                procId, instId, stepId, taskId, activeStepId);
        
        // activeStepId 不为空时优先使用，用于详情页步骤条切换
        String effectiveStepId = (activeStepId != null && !activeStepId.isBlank()) ? activeStepId : stepId;
        
        // 构建基本信息
        ProcessInstanceProfileVO.ProcessInstanceProfileVOBuilder builder = 
                ProcessInstanceProfileVO.builder()
                        .procId(procId)
                        .instId(instId)
                        .stepId(effectiveStepId)
                        .taskId(taskId)
                        .variables(new HashMap<>());
        
        // 设置默认按钮列表
        builder.funList(buildDefaultFunList());
        
        if (instId != null && !instId.isBlank()) {
            InstInfo instInfo = instInfoRepository.findByInstId(instId).orElse(null);
            if (instInfo != null) {
                // 填充基本信息
                builder.name(instInfo.getName())
                        .sn(instInfo.getSn())
                        .status(instInfo.getStatus())
                        // 开发时间：2026-09-11 作者：chenweihua — 恢复紧急程度字段映射
                        .urgency(instInfo.getUrgency())
                        .urgencyName(resolveUrgencyName(instInfo.getUrgency()))
                        .starter(instInfo.getStarter())
                        .startTime(instInfo.getCreateTime() != null ? 
                                instInfo.getCreateTime().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")) : null);
                
                // 填充布局配置
                try {
                    Map<String, Object> tempProfile = new HashMap<>();
                    enrichProfileLayoutConfig(tempProfile, instInfo);
                    
                    // 取出按钮列表
                    Object funListObj = tempProfile.get("funList");
                    if (funListObj instanceof List) {
                        builder.funList((List<Map<String, Object>>) funListObj);
                    }
                    
                    // 取出表单配置
                    Object formConfigObj = tempProfile.get("formConfig");
                    if (formConfigObj instanceof Map) {
                        builder.formConfig((Map<String, Object>) formConfigObj);
                    }
                } catch (Exception e) {
                    log.warn("填充布局配置失败: instId={}, error={}", instId, e.getMessage());
                    builder.funList(buildDefaultFunList());
                }
            }
        }
        
        return builder.build();
    }

    /**
     * 填充布局配置
     * 
     * @param profile 输出参数
     * @param instInfo 流程实例领域模型
     */
    private void enrichProfileLayoutConfig(Map<String, Object> profile, InstInfo instInfo) {
        try {
            // 查询步骤配置
            String modelId = resolveModelId(instInfo);
            if (modelId == null || modelId.isBlank()) {
                applyDefaultLayoutConfig(profile);
                return;
            }
            
            List<StepSetting> settings = stepSettingRepository.listActive(modelId);
            if (settings == null || settings.isEmpty()) {
                log.warn("步骤配置为空，使用默认配置: modelId={}", modelId);
                applyDefaultLayoutConfig(profile);
                return;
            }
            
            // 聚合配置字段
            String pcStepShowPosition = null;
            String pcStepShowStyle = null;
            Boolean showStepFlag = null;
            Boolean showPublicAttFlag = null;
            Boolean showRelatedDataFlag = null;
            Boolean showOpinionFlag = null;
            
            for (StepSetting setting : settings) {
                if (pcStepShowPosition == null && setting.getPcStepPosition() != null) {
                    pcStepShowPosition = setting.getPcStepPosition();
                }
                if (pcStepShowStyle == null && setting.getPcStepStyle() != null) {
                    pcStepShowStyle = setting.getPcStepStyle();
                }
                if (showStepFlag == null && setting.getShowProcessStepChart() != null) {
                    showStepFlag = setting.getShowProcessStepChart() != 0;
                }
                if (showPublicAttFlag == null && setting.getShowPublicAtt() != null) {
                    showPublicAttFlag = setting.getShowPublicAtt() == 1;
                }
                if (showRelatedDataFlag == null && setting.getShowRelatedData() != null) {
                    showRelatedDataFlag = setting.getShowRelatedData() == 1;
                }
                if (showOpinionFlag == null && setting.getShowOpinionEdit() != null) {
                    showOpinionFlag = setting.getShowOpinionEdit() == 1;
                }
            }
            
            // 填充到 profile
            profile.put("pcStepShowPosition", pcStepShowPosition != null ? pcStepShowPosition : "up");
            profile.put("pcStepShowStyle", pcStepShowStyle != null ? pcStepShowStyle : "1");
            profile.put("showStepFlag", showStepFlag != null ? showStepFlag : true);
            profile.put("showPublicAttFlag", showPublicAttFlag != null ? showPublicAttFlag : true);
            profile.put("showRelatedDataFlag", showRelatedDataFlag != null ? showRelatedDataFlag : true);
            profile.put("showOpinionFlag", showOpinionFlag != null ? showOpinionFlag : true);
            
            // 构建表单配置
            profile.put("formConfig", buildFormConfig(settings));
            
            // 构建按钮列表
            profile.put("funList", buildFunList(settings, modelId));
            
        } catch (Exception e) {
            log.error("填充布局配置失败: instId={}, error={}", instInfo.getInstId(), e.getMessage(), e);
            applyDefaultLayoutConfig(profile);
        }
    }

    /**
     * 解析 modelId
     * 
     * @param instInfo 流程实例领域模型
     * @return modelId
     */
    private String resolveModelId(InstInfo instInfo) {
        // 优先使用 modelid 字段
        if (instInfo.getModelid() != null && !instInfo.getModelid().isBlank() && !instInfo.getModelid().contains(":")) {
            return instInfo.getModelid();
        }
        
        // 从 procId 解析
        if (instInfo.getProcId() != null && instInfo.getProcId().contains(":")) {
            return instInfo.getProcId().split(":")[0];
        }
        
        return instInfo.getProcId();
    }

    /**
     * 构建表单配置
     * 
     * @param settings 步骤配置列表
     * @return 表单配置
     */
    private Map<String, Object> buildFormConfig(List<StepSetting> settings) {
        Map<String, Object> result = new HashMap<>();
        result.put("formId", "");
        result.put("formName", "");
        result.put("formVersion", "");
        result.put("formType", "custom");
        result.put("formUrl", "");
        result.put("fields", List.of());
        result.put("tabs", List.of());
        
        // 取第一个有表单配置的步骤
        for (StepSetting setting : settings) {
            if (setting.getFormConfig() != null && !setting.getFormConfig().isBlank()) {
                try {
                    Map<String, Object> formConfig = OBJECT_MAPPER.readValue(setting.getFormConfig(), Map.class);
                    if (formConfig != null) {
                        result.putAll(formConfig);
                        break;
                    }
                } catch (Exception e) {
                    log.warn("解析表单配置失败: {}", e.getMessage());
                }
            }
        }
        
        return result;
    }

    /**
     * 构建按钮列表
     * 
     * @param settings 步骤配置列表
     * @param modelId 模型ID
     * @return 按钮列表
     */
    private List<Map<String, Object>> buildFunList(List<StepSetting> settings, String modelId) {
        // 优先从步骤配置中解析
        for (StepSetting setting : settings) {
            if (setting.getButtonConfig() != null && !setting.getButtonConfig().isBlank()) {
                try {
                    Map<String, Object> buttonConfig = OBJECT_MAPPER.readValue(setting.getButtonConfig(), Map.class);
                    if (buttonConfig != null && buttonConfig.containsKey("list")) {
                        return parseButtonList((List<?>) buttonConfig.get("list"));
                    }
                } catch (Exception e) {
                    log.warn("解析按钮配置失败: {}", e.getMessage());
                }
            }
        }
        
        // 从数据库查询
        try {
            var dbButtons = flowButtonConfigMapper.selectVisibleByDefinitionId(modelId);
            if (dbButtons != null && !dbButtons.isEmpty()) {
                List<Map<String, Object>> funList = new ArrayList<>();
                for (var button : dbButtons) {
                    Map<String, Object> btn = new HashMap<>();
                    btn.put("key", button.getButtonCode());
                    btn.put("label", button.getButtonName());
                    btn.put("foldFlag", false);
                    btn.put("position", 0);
                    btn.put("disabled", button.getIsEnabled() == null || button.getIsEnabled() == 0);
                    funList.add(btn);
                }
                return funList;
            }
        } catch (Exception e) {
            log.warn("查询按钮配置失败: modelId={}, error={}", modelId, e.getMessage());
        }
        
        // 返回默认按钮列表
        return buildDefaultFunList();
    }

    /**
     * 解析按钮列表
     * 
     * @param list 按钮配置列表
     * @return 按钮列表
     */
    private List<Map<String, Object>> parseButtonList(List<?> list) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (Object item : list) {
            if (item instanceof Map) {
                Map<?, ?> map = (Map<?, ?>) item;
                Map<String, Object> btn = new HashMap<>();
                btn.put("key", map.get("key"));
                btn.put("label", map.get("label"));
                btn.put("foldFlag", map.get("foldFlag"));
                btn.put("position", map.get("position"));
                btn.put("disabled", map.get("disabled"));
                result.add(btn);
            }
        }
        return result;
    }

    /**
     * 构建默认按钮列表
     * 
     * @return 默认按钮列表
     */
    private List<Map<String, Object>> buildDefaultFunList() {
        Object[][] buttons = {
                {"print", "打印", true, 0},
                {"saveDraft", "暂存", false, 0},
                {"submit", "提交", false, 0},
                {"addTempSignUser", "临时加签", true, 0},
                {"procImage", "流程图", true, 0},
                {"instLog", "日志", true, 0},
                {"sendBack", "退回", false, 0},
                {"copyTo", "抄送", true, 0},
                {"holdUp", "挂起", true, 0},
                {"freeSubmit", "自由调转", true, 0},
                {"instEnd", "结束流程", true, 0},
                {"instInfo", "流程详情", true, 0},
                {"entrust", "委托", true, 0}
        };
        
        List<Map<String, Object>> result = new ArrayList<>();
        for (Object[] button : buttons) {
            Map<String, Object> btn = new HashMap<>();
            btn.put("key", button[0]);
            btn.put("label", button[1]);
            btn.put("foldFlag", button[2]);
            btn.put("position", button[3]);
            result.add(btn);
        }
        return result;
    }

    /**
     * 应用默认布局配置
     * 
     * @param profile 输出参数
     */
    private void applyDefaultLayoutConfig(Map<String, Object> profile) {
        profile.put("pcStepShowPosition", "up");
        profile.put("pcStepShowStyle", "1");
        profile.put("showStepFlag", true);
        profile.put("showPublicAttFlag", true);
        profile.put("showRelatedDataFlag", true);
        profile.put("showOpinionFlag", true);
        profile.put("formConfig", buildFormConfig(List.of()));
        profile.put("funList", buildDefaultFunList());
    }

    /**
     * 获取流程发起表单配置
     * 
     * @param procKey 流程定义Key
     * @return 表单配置JSON
     */
    public String getStartForm(String procKey) {
        log.info("获取流程发起表单配置: procKey={}", procKey);
        
        org.flowengine.workflow.domain.model.instance.ProcessInstance processInstance = 
                processInstanceRepository.findByProcKey(procKey).orElse(null);
        if (processInstance == null) {
            log.warn("流程不存在: procKey={}", procKey);
            return "{}";
        }
        
        String formId = processInstance.getFormId();
        if (formId == null || formId.isBlank()) {
            log.info("流程未配置表单: procKey={}", procKey);
            return "{}";
        }
        
        Map<String, Object> formConfig = new HashMap<>();
        formConfig.put("formId", formId);
        formConfig.put("formName", processInstance.getName());
        formConfig.put("formVersion", processInstance.getFrmVer());
        formConfig.put("formType", "custom");
        formConfig.put("fields", List.of());
        
        try {
            return OBJECT_MAPPER.writeValueAsString(formConfig);
        } catch (Exception e) {
            log.error("序列化表单配置失败: procKey={}, error={}", procKey, e.getMessage());
            return "{}";
        }
    }

    /**
     * 获取流程定义详情
     * 
     * @param procKey 流程定义Key
     * @return 流程定义信息
     */
    public org.flowengine.workflow.application.workflow.vo.InstInfoVO getProcessDefinition(String procKey) {
        log.info("获取流程定义: procKey={}", procKey);
        
        org.flowengine.workflow.domain.model.instance.ProcessInstance processInstance = 
                processInstanceRepository.findByProcKey(procKey).orElse(null);
        if (processInstance == null) {
            log.warn("流程不存在: procKey={}", procKey);
            return null;
        }
        
        return org.flowengine.workflow.application.workflow.converter.WorkflowPOConverter.INSTANCE
                .toInstInfoVOFromDomain(processInstance);
    }

    /**
     * 紧急程度编码转显示名
     * 开发时间：2026-09-11
     * 作者：chenweihua
     */
    private String resolveUrgencyName(String urgency) {
        if (urgency == null || urgency.isBlank()) {
            return null;
        }
        return switch (urgency) {
            case "general" -> "普通";
            case "urgent" -> "紧急";
            case "very_urgent" -> "非常紧急";
            default -> urgency;
        };
    }

    /**
     * 保存表单数据
     * 
     * @param instId 流程实例ID
     * @param formData 表单数据
     */
    public void saveFormData(String instId, Map<String, Object> formData) {
        log.info("保存表单数据: instId={}, dataSize={}", instId, formData != null ? formData.size() : 0);
        
        if (formData == null || formData.isEmpty()) {
            log.info("表单数据为空，跳过保存: instId={}", instId);
            return;
        }
        
        try {
            // 先尝试批量设置流程变量（性能优化）
            Map<String, Object> validData = new HashMap<>();
            for (Map.Entry<String, Object> entry : formData.entrySet()) {
                String key = entry.getKey();
                Object value = entry.getValue();
                if (key != null && !key.isBlank() && value != null) {
                    validData.put(key, value);
                }
            }
            
            if (!validData.isEmpty()) {
                for (Map.Entry<String, Object> entry : validData.entrySet()) {
                    lifecycleService.getFlowableEngineService().setVariable(instId, entry.getKey(), entry.getValue());
                }
                log.info("表单数据保存成功: instId={}, validFields={}", instId, validData.size());
            }
        } catch (Exception e) {
            log.error("保存表单数据失败: instId={}", instId, e);
        }
    }
}
