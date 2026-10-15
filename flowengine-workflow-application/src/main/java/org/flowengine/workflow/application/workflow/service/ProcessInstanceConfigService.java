package org.flowengine.workflow.application.workflow.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.dto.ProcessInstanceProfileVO;
import org.flowengine.workflow.domain.model.definition.FlowButtonConfig;
import org.flowengine.workflow.domain.model.definition.StepSetting;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.model.instance.StepInstance;
import org.flowengine.workflow.domain.repository.FlowButtonConfigRepository;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.repository.StepInstanceRepository;
import org.flowengine.workflow.domain.repository.StepSettingRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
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

    /** 时间格式化（yyyy-MM-dd HH:mm:ss，前端按此格式解析） */
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /**
     * 已结束流程状态码集合。
     *
     * 开发时间：2026-10-05
     * 作者：chenweihua
     * 说明：与前端 detail.vue `isEnded = status === 3 || 9 || 99` 严格对齐；
     *      非结束态一律按"进行中"处理（取当前所在步骤）。
     */
    private static final Set<Integer> ENDED_STATUS = Set.of(3, 9, 99);

    private final InstInfoRepository instInfoRepository;
    private final StepSettingRepository stepSettingRepository;
    private final StepInstanceRepository stepInstanceRepository;
    private final FlowButtonConfigRepository flowButtonConfigRepository;
    // 20261015-P1-5b：原此处注入了 JdbcTemplate，但全类无任何调用点（死注入），
    // 直接移除——既清理了无意义的 Spring 依赖，也避免它继续被架构审计算作
    // 「application 层持有 JDBC 句柄」的证据。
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
     * <p>配置加载规则（开发时间：2026-10-05 / 作者：chenweihua）：
     * <ol>
     *   <li><b>版本严格对应</b>：只应用与实例自身 procVersion 完全相同的步骤配置，
     *       绝不用最新版本的配置去套旧版本实例（版本不符时宁可回退默认布局）。</li>
     *   <li><b>用户点了步骤条</b>（activeStepId 非空）→ 加载<b>所点步骤</b>的配置。</li>
     *   <li><b>已完成流程</b>（status ∈ {3,9,99}）→ 加载<b>最后一个任务步骤</b>的配置（排除结束节点）。</li>
     *   <li><b>进行中流程</b> → 加载<b>当前所在步骤</b>的配置。</li>
     * </ol>
     *
     * @param procId       流程定义ID
     * @param instId       实例ID
     * @param stepId       步骤ID（兼容旧接口；activeStepId 缺失时的次要候选）
     * @param taskId       任务ID
     * @param activeStepId 用户点击步骤条时传入的目标步骤ID，优先级最高
     * @return 流程详情VO
     */
    public ProcessInstanceProfileVO getProfileDetail(String procId, String instId, String stepId, String taskId, String activeStepId) {
        log.info("获取流程详情: procId={}, instId={}, stepId={}, taskId={}, activeStepId={}",
                procId, instId, stepId, taskId, activeStepId);

        // 构建基本信息
        ProcessInstanceProfileVO.ProcessInstanceProfileVOBuilder builder =
                ProcessInstanceProfileVO.builder()
                        .procId(procId)
                        .instId(instId)
                        .taskId(taskId)
                        .variables(new HashMap<>());

        // 设置默认按钮列表
        builder.funList(buildDefaultFunList());

        if (instId == null || instId.isBlank()) {
            builder.stepId(activeStepId != null && !activeStepId.isBlank() ? activeStepId : stepId);
            return builder.build();
        }

        InstInfo instInfo = instInfoRepository.findByInstId(instId).orElse(null);
        if (instInfo == null) {
            builder.stepId(activeStepId != null && !activeStepId.isBlank() ? activeStepId : stepId);
            return builder.build();
        }

        // 填充基本信息
        builder.name(instInfo.getName())
                .sn(instInfo.getSn())
                .status(instInfo.getStatus())
                // 开发时间：2026-09-11 作者：chenweihua — 恢复紧急程度字段映射
                .urgency(instInfo.getUrgency())
                .urgencyName(resolveUrgencyName(instInfo.getUrgency()))
                .starter(instInfo.getStarter())
                .startTime(instInfo.getCreateTime() != null ?
                        instInfo.getCreateTime().format(DATE_FORMATTER) : null)
                .curStepId(instInfo.getCurrentStepId())
                .curStepName(instInfo.getCurrentStepName())
                .curTaskId(instInfo.getTaskid());

        // 步骤列表：前端步骤条依赖此字段渲染 + 决定默认选中项（原实现从未填充 → 步骤条为空）
        List<Map<String, Object>> steps = buildSteps(instInfo);
        builder.steps(steps);

        // 按规则推导本次要应用的步骤配置所属 stepId
        String effectiveStepId = resolveEffectiveStepId(instInfo, steps, activeStepId, stepId);
        builder.stepId(effectiveStepId);

        // 填充布局配置（版本严格对应 + 指定步骤）
        try {
            Map<String, Object> tempProfile = new HashMap<>();
            enrichProfileLayoutConfig(tempProfile, instInfo, effectiveStepId);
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
            // 取出布局 / UI flag（原实现只取了 funList + formConfig，8 个 flag 全部丢失 → 前端走兜底）
            applyLayoutFlags(builder, tempProfile);
        } catch (Exception e) {
            log.warn("填充布局配置失败: instId={}, error={}", instId, e.getMessage());
            builder.funList(buildDefaultFunList());
        }

        return builder.build();
    }

    /**
     * 构建前端流程步骤列表（字段与前端 FlowStep 对齐）。
     *
     * 开发时间：2026-10-05
     * 作者：chenweihua
     * 说明：frontend detail.vue 依赖 profile.steps[] 渲染步骤条，并按步骤 status
     *      （process=进行中 / finish=已办 / wait=未到达）决定默认选中步骤。
     *      本方法直接从 fe_wf_inst_step 读取，按 sort_no 升序，最坏 O(n) 且 n 为步骤数（通常 &lt; 20）。
     *
     * @param instInfo 流程实例
     * @return 前端步骤列表；查询失败返回空列表（不抛异常）
     */
    private List<Map<String, Object>> buildSteps(InstInfo instInfo) {
        List<StepInstance> instances;
        try {
            instances = stepInstanceRepository.findByProcessInstanceId(instInfo.getInstId());
        } catch (Exception e) {
            log.warn("查询实例步骤失败: instId={}, error={}", instInfo.getInstId(), e.getMessage());
            return List.of();
        }
        if (instances == null || instances.isEmpty()) {
            return List.of();
        }

        String curStepId = instInfo.getCurrentStepId();
        List<Map<String, Object>> steps = new ArrayList<>(instances.size());
        int idx = 0;
        for (StepInstance si : instances) {
            // 只保留有步骤定义 ID 的记录，避免脏数据污染步骤条
            if (si.getStepDefinitionId() == null || si.getStepDefinitionId().isBlank()) {
                continue;
            }
            boolean finished = si.getEndTime() != null;

            Map<String, Object> step = new LinkedHashMap<>(16);
            // id 缺失时用 stepDefinitionId 兜底，保证前端 v-for key 始终有值（脏数据防护）
            step.put("id", si.getId() != null ? si.getId() : si.getStepDefinitionId());
            step.put("instanceId", instInfo.getInstId());
            step.put("stepDefinitionId", si.getStepDefinitionId());
            step.put("name", si.getStepName());
            step.put("index", idx++);
            // status 口径：process=进行中 / finish=已办 / wait=未到达
            step.put("status", finished ? "finish"
                    : (si.getStepDefinitionId().equals(curStepId) ? "process" : "wait"));
            step.put("assigneeId", si.getAssignee());
            step.put("assigneeName", null);
            step.put("startTime", formatTime(si.getStartTime()));
            step.put("endTime", formatTime(si.getEndTime()));
            step.put("dealTime", formatTime(si.getEndTime()));
            step.put("opinion", null);
            step.put("approvalResult", null);
            step.put("needSignature", false);
            step.put("needStamp", false);
            step.put("stampUrl", null);
            step.put("stepUserFlag", false);
            step.put("clickFlag", si.getAssignee() == null || si.getAssignee().isBlank());
            steps.add(step);
        }
        return steps;
    }

    /**
     * 按业务规则推导本次要应用的步骤配置所属 stepId。
     *
     * 开发时间：2026-10-05
     * 作者：chenweihua
     * 规则优先级：
     * <ol>
     *   <li>用户点击了步骤条（activeStepId 非空）→ 所点步骤；</li>
     *   <li>已完成流程（status ∈ {3,9,99}）→ 最后一个<b>任务</b>步骤（status=finish，天然排除结束事件）；</li>
     *   <li>进行中流程 → 当前所在步骤（status=process；缺失时回退 instInfo.currentStepId）；</li>
     *   <li>兜底 → 入参 stepId。</li>
     * </ol>
     *
     * @param instInfo     流程实例
     * @param steps        已构建的步骤列表（可能为空）
     * @param activeStepId 用户点击的步骤定义ID
     * @param stepId       兼容入参
     * @return 目标步骤定义ID；全部无法定位时返回 null 或 stepId
     */
    private String resolveEffectiveStepId(InstInfo instInfo, List<Map<String, Object>> steps,
                                          String activeStepId, String stepId) {
        // 1. 用户点击步骤条 —— 最高优先级
        if (activeStepId != null && !activeStepId.isBlank()) {
            return activeStepId;
        }
        if (steps == null || steps.isEmpty()) {
            return stepId;
        }

        boolean ended = instInfo.getStatus() != null && ENDED_STATUS.contains(instInfo.getStatus());

        if (ended) {
            // 2. 已完成流程：从后往前找第一个 finish 的步骤 = 最后一个任务步骤（无结束节点记录，天然排除）
            for (int i = steps.size() - 1; i >= 0; i--) {
                if ("finish".equals(steps.get(i).get("status"))) {
                    return (String) steps.get(i).get("stepDefinitionId");
                }
            }
            // 无 finish 记录时回退实例 currentStepId
            return instInfo.getCurrentStepId() != null ? instInfo.getCurrentStepId() : stepId;
        }

        // 3. 进行中流程：当前所在步骤
        for (Map<String, Object> s : steps) {
            if ("process".equals(s.get("status"))) {
                return (String) s.get("stepDefinitionId");
            }
        }
        // 回退 instInfo.currentStepId（fe_wf_inst_info 权威字段）
        if (instInfo.getCurrentStepId() != null && !instInfo.getCurrentStepId().isBlank()) {
            return instInfo.getCurrentStepId();
        }
        return stepId;
    }

    /**
     * 把临时 profile Map 中的布局 / UI flag 搬到 VO。
     *
     * 开发时间：2026-10-05
     * 作者：chenweihua
     * 说明：原实现只取了 funList + formConfig，导致 VO 中已声明的 8 个 flag 字段
     *      永远为 null，前端只能走兜底值 —— 用户在步骤设置里配的"是否显示步骤条/公共附件/
     *      相关数据/意见"全部失效。此处统一搬运，字段一一对应。
     *
     * @param builder     VO builder
     * @param tempProfile 布局配置临时 Map
     */
    @SuppressWarnings("unchecked")
    private void applyLayoutFlags(ProcessInstanceProfileVO.ProcessInstanceProfileVOBuilder builder,
                                  Map<String, Object> tempProfile) {
        builder.pcStepShowPosition((String) tempProfile.get("pcStepShowPosition"));
        builder.pcStepShowStyle((String) tempProfile.get("pcStepShowStyle"));
        builder.showStepFlag((Boolean) tempProfile.get("showStepFlag"));
        builder.showPublicAttFlag((Boolean) tempProfile.get("showPublicAttFlag"));
        builder.showRelatedDataFlag((Boolean) tempProfile.get("showRelatedDataFlag"));
        builder.showOpinionFlag((Boolean) tempProfile.get("showOpinionFlag"));
    }

    /**
     * 时间格式化：null 安全。
     */
    private String formatTime(LocalDateTime time) {
        return time == null ? null : time.format(DATE_FORMATTER);
    }

    /**
     * 填充布局配置（未指定步骤）。
     *
     * @param profile 输出参数
     * @param instInfo 流程实例领域模型
     */
    private void enrichProfileLayoutConfig(Map<String, Object> profile, InstInfo instInfo) {
        enrichProfileLayoutConfig(profile, instInfo, null);
    }

    /**
     * 填充布局配置（按实例自身版本 + 指定步骤精准读取）。
     *
     * 开发时间：2026-10-05
     * 作者：chenweihua
     * 说明：原实现只用 listActive(modelId)（= MAX(proc_version)）跨步骤聚合，
     *      既忽略实例自身版本、也忽略当前步骤，导致详情页读到别的版本 / 别的步骤的配置。
     *      现严格按 (实例版本, activeStepId) 读取。
     *
     * <p><b>版本严格对应（硬约束）</b>：实例版本与配置版本不一致时，绝不应用其他版本的配置，
     * 直接回退默认布局 —— "不是同一版本的配置不要应用"。仅在实例版本无法解析（proc_id 异常）
     * 这一种情况下，才用最新版本兜底，避免页面完全无配置可用。
     *
     * @param profile      输出参数
     * @param instInfo     流程实例领域模型
     * @param activeStepId 本次要应用的步骤定义 ID（为空则按整版本聚合）
     */
    private void enrichProfileLayoutConfig(Map<String, Object> profile, InstInfo instInfo, String activeStepId) {
        try {
            String modelId = resolveModelId(instInfo);
            if (modelId == null || modelId.isBlank()) {
                applyDefaultLayoutConfig(profile);
                return;
            }

            // 按实例自身版本读取：proc_id 形如 model_xxx:8:15004（modelKey:version:deploymentId）
            Integer procVersion = resolveInstanceProcVersion(instInfo);
            List<StepSetting> settings;
            if (procVersion != null) {
                // 版本严格对应：只认该版本的配置
                settings = stepSettingRepository.listByModelVersion(modelId, procVersion);
                if (settings == null || settings.isEmpty()) {
                    log.warn("实例版本无步骤配置，按版本严格对应原则回退默认布局（不应用其他版本）: modelId={}, procVersion={}",
                            modelId, procVersion);
                    applyDefaultLayoutConfig(profile);
                    return;
                }
            } else {
                // 实例版本无法解析（proc_id 缺失/格式异常）→ 取最新版本兜底，避免页面完全不可用
                log.warn("无法解析实例版本，回退最新版本: modelId={}, procId={}", modelId,
                        instInfo == null ? null : instInfo.getProcId());
                settings = stepSettingRepository.listActive(modelId);
                if (settings == null || settings.isEmpty()) {
                    log.warn("步骤配置为空，使用默认配置: modelId={}", modelId);
                    applyDefaultLayoutConfig(profile);
                    return;
                }
            }

            // 按当前步骤精准取配置：命中该 step 时只聚合该 step，未命中则保持整版本聚合
            List<StepSetting> scoped = settings;
            if (activeStepId != null && !activeStepId.isBlank()) {
                for (StepSetting setting : settings) {
                    if (activeStepId.equals(setting.getStepId())) {
                        scoped = List.of(setting);
                        break;
                    }
                }
            }

            // 聚合配置字段
            String pcStepShowPosition = null;
            String pcStepShowStyle = null;
            Boolean showStepFlag = null;
            Boolean showPublicAttFlag = null;
            Boolean showRelatedDataFlag = null;
            Boolean showOpinionFlag = null;

            for (StepSetting setting : scoped) {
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
            profile.put("formConfig", buildFormConfig(scoped));

            // 构建按钮列表
            profile.put("funList", buildFunList(scoped, modelId));

        } catch (Exception e) {
            log.error("填充布局配置失败: instId={}, error={}", instInfo.getInstId(), e.getMessage(), e);
            applyDefaultLayoutConfig(profile);
        }
    }

    /**
     * 解析实例自身的流程版本号。
     *
     * 开发时间：2026-10-05
     * 作者：chenweihua
     * 说明：fe_wf_inst_info.proc_id 为 Flowable 流程定义 ID，格式 {modelKey}:{version}:{deploymentId}，
     *      取中间段作为业务版本号（与 fe_wf_step_setting_legacy.proc_version 对齐）；
     *      解析失败返回 null，由调用方回退 listActive，保证不抛错、不退化。
     *
     * @param instInfo 流程实例领域模型
     * @return 业务版本号；无法解析返回 null
     */
    private Integer resolveInstanceProcVersion(InstInfo instInfo) {
        String procId = instInfo == null ? null : instInfo.getProcId();
        if (procId == null || procId.isBlank()) {
            return null;
        }
        String[] parts = procId.split(":");
        if (parts.length < 2) {
            return null;
        }
        try {
            int version = Integer.parseInt(parts[1].trim());
            return version >= 1 ? version : null;
        } catch (NumberFormatException ignore) {
            return null;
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
            List<FlowButtonConfig> dbButtons = flowButtonConfigRepository.findVisibleByDefinitionId(modelId);
            if (dbButtons != null && !dbButtons.isEmpty()) {
                List<Map<String, Object>> funList = new ArrayList<>();
                for (FlowButtonConfig button : dbButtons) {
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
                    lifecycleService.getFlowableEngineGateway().setVariable(instId, entry.getKey(), entry.getValue());
                }
                log.info("表单数据保存成功: instId={}, validFields={}", instId, validData.size());
            }
        } catch (Exception e) {
            log.error("保存表单数据失败: instId={}", instId, e);
        }
    }
}
