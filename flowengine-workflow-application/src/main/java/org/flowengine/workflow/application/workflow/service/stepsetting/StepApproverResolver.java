package org.flowengine.workflow.application.workflow.service.stepsetting;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.exception.WorkflowBusinessException;
import org.flowengine.workflow.application.workflow.repo.StepSettingLegacyRepository;
import org.flowengine.workflow.application.workflow.service.UserResolveAppService;
import org.flowengine.workflow.domain.model.user.UserResolveContext;
import org.flowengine.workflow.infrastructure.workflow.persistence.StepSettingPO;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 步骤审批人解析器 —— PR #3 硬阻塞核心。
 *
 * <p>职责：
 * <ul>
 *   <li>读 step 配置（v3 → legacy 兜底）</li>
 *   <li>从 {@code userConfig} 抽 {@code sponsorList} + {@code participantList}</li>
 *   <li>把"主办人 + 经办人"展开成用户 ID 列表（不解析用户组，留给 UserResolveAppService）</li>
 *   <li>无配置 / 配置为空 / 无审批人 → 抛 {@link WorkflowBusinessException#stepHasNoApprover}（HTTP 400）</li>
 * </ul>
 *
 * <p>设计取舍：
 * <ul>
 *   <li>不解析用户组（sponsorUserGroup / participantUserGroup 等）—— 那部分逻辑仍由各调用方
 *       （UserResolveAppService / 各 service 的 resolveUserGroup）负责。本解析器只判断"配置是否指明了审批人来源"</li>
 *   <li>v3 表已 0 行，但保留 fallback 兼容（万一未来某些实例仍走 v3）</li>
 *   <li>硬阻塞发生在"判断是否有审批人"语义，不发生在"用户组解析"语义——后者仍交给现有逻辑</li>
 * </ul>
 *
 * @author weihua
 * @since 2026-08-05
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StepApproverResolver {

    private final StepSettingLegacyRepository legacyRepository;
    private final ObjectMapper objectMapper;
    /** 20260805-P0-fix (#23)：集成 UserResolveAppService 用于解析展开用户组 */
    private final UserResolveAppService userResolveAppService;

    /** 用于把 legacy 表读出的 user_config 字符串解析为 Map */
    private static final TypeReference<Map<String, Object>> USER_CONFIG_TYPE = new TypeReference<>() {};

    /**
     * 取 step 配置的原始 userConfig 字符串（legacy 字段）。
     * <p>PR #5 起：v3 表已 DROP（fe_wf_step_setting_v3 不再存在），本方法只走 legacy 表（fe_wf_step_setting_legacy）。
     * <p>20260805-P0-fix：必须传 procVersion，按 (modelId, procVersion, stepId) 三元组精确读取。
     * 旧接口缺 procVersion 走 findLatest 会跨版本读错。
     *
     * @return JSON 字符串；step 无配置 → 抛 STEP_HAS_NO_APPROVER
     */
    public String loadUserConfigJson(String modelId, Integer procVersion, String stepId) {
        Optional<StepSettingPO> poOpt = legacyRepository.findOne(modelId, procVersion, stepId);
        if (poOpt.isEmpty()) {
            log.warn("[StepApprover] step 无配置: modelId={}, procVersion={}, stepId={}",
                    modelId, procVersion, stepId);
            throw WorkflowBusinessException.stepHasNoApprover(stepId);
        }
        String userConfig = poOpt.get().getUserConfig();
        if (userConfig == null || userConfig.isBlank()) {
            log.warn("[StepApprover] userConfig 为空: modelId={}, procVersion={}, stepId={}",
                    modelId, procVersion, stepId);
            throw WorkflowBusinessException.stepHasNoApprover(stepId);
        }
        return userConfig;
    }

    /**
     * 兼容旧调用：缺 procVersion → 走 findLatest(modelId, stepId)。
     * @deprecated 20260805 用 {@link #loadUserConfigJson(String, Integer, String)} 替代
     */
    @Deprecated
    public String loadUserConfigJson(String modelId, String stepId) {
        Optional<StepSettingPO> poOpt = legacyRepository.findLatest(modelId, stepId);
        if (poOpt.isEmpty()) {
            log.warn("[StepApprover] step 无配置(legacy): modelId={}, stepId={}", modelId, stepId);
            throw WorkflowBusinessException.stepHasNoApprover(stepId);
        }
        String userConfig = poOpt.get().getUserConfig();
        if (userConfig == null || userConfig.isBlank()) {
            throw WorkflowBusinessException.stepHasNoApprover(stepId);
        }
        return userConfig;
    }

    /**
     * 从 userConfig JSON 抽 sponsor + participant 两个用户组引用列表。
     * <p>本方法只识别"配置中是否有指明审批人来源"，**不解析具体用户**。
     * <p>判定规则：
     * <ul>
     *   <li>userConfig 整体为空 / null → 抛错</li>
     *   <li>{@code sponsorList} 或 {@code participantList} 至少一个非空 → 视为"配置了审批人"</li>
     *   <li>两者都缺/都为空数组 → 视为"未配置审批人" → 抛错</li>
     * </ul>
     *
     * @return 拆好的 sponsor / participant 两个引用列表（任一可能为空，但至少其一非空）
     * @throws WorkflowBusinessException 步骤无审批人（HTTP 400 STEP_HAS_NO_APPROVER）
     */
    public ApproverRefs extractApproverRefs(String userConfigJson, String stepId) {
        if (userConfigJson == null || userConfigJson.isBlank()) {
            throw WorkflowBusinessException.stepHasNoApprover(stepId);
        }
        Map<String, Object> map;
        try {
            map = objectMapper.readValue(userConfigJson, USER_CONFIG_TYPE);
        } catch (Exception e) {
            log.warn("[StepApprover] userConfig 解析失败, 视为无审批人: stepId={}, err={}",
                    stepId, e.getMessage());
            throw WorkflowBusinessException.stepHasNoApprover(stepId);
        }
        List<Object> sponsorRefs = asList(map.get("sponsorList"));
        List<Object> participantRefs = asList(map.get("participantList"));
        if (sponsorRefs.isEmpty() && participantRefs.isEmpty()) {
            log.info("[StepApprover] sponsorList/participantList 都为空: stepId={}", stepId);
            throw WorkflowBusinessException.stepHasNoApprover(stepId);
        }
        return new ApproverRefs(sponsorRefs, participantRefs);
    }

    /**
     * 高阶封装：直接拿到解析后的"主办人 + 经办人引用列表"。
     * <p>如果 step 未配置 → 抛错；调用方无需判空。
     * <p>20260805-P0-fix：必须传 procVersion，按三元组精确读取。
     */
    public ApproverRefs loadAndExtract(String modelId, Integer procVersion, String stepId) {
        String json = loadUserConfigJson(modelId, procVersion, stepId);
        return extractApproverRefs(json, stepId);
    }

    /**
     * @deprecated 20260805 用 {@link #loadAndExtract(String, Integer, String)} 替代
     */
    @Deprecated
    public ApproverRefs loadAndExtract(String modelId, String stepId) {
        String json = loadUserConfigJson(modelId, stepId);
        return extractApproverRefs(json, stepId);
    }

    /**
     * 20260805-P0-fix (#23)：高级封装 —— 从 step 配置展开"完整的主办人 + 经办人"用户列表。
     * <p>流程：loadUserConfigJson(三键) → parse JSON → 逐项 userGroup 调 UserResolveAppService → 拼接。
     * <p>调用方（如 SubmitPostProcessService）只需一行代码即可拿到"实际可用的用户 ID 列表"。
     *
     * @param modelId      流程模型 ID
     * @param procVersion  业务版本号
     * @param stepId       BPMN 节点 ID
     * @param instId       流程实例 ID（用于 stepSponsor/stepParticipant/ccUser 等运行时字段）
     * @param starterId    发起人 ID（用于 sponsorSuperior/starterSuperior/starterDeptHead 等）
     * @param formData     表单数据（用于 stepformUser 类型）
     * @return 解析结果
     */
    public ResolvedApprovers resolveApprovers(String modelId, Integer procVersion, String stepId,
                                              String instId, String starterId,
                                              Map<String, Object> formData) {
        log.info("[StepApprover/resolveApprovers] modelId={}, procVersion={}, stepId={}, instId={}, starterId={}",
                modelId, procVersion, stepId, instId, starterId);
        // 1. 取 userConfig JSON
        String json = loadUserConfigJson(modelId, procVersion, stepId);
        Map<String, Object> config;
        try {
            config = objectMapper.readValue(json, USER_CONFIG_TYPE);
        } catch (Exception e) {
            log.warn("[StepApprover/resolveApprovers] config JSON 解析失败: stepId={}, err={}", stepId, e.getMessage());
            throw WorkflowBusinessException.stepHasNoApprover(stepId);
        }
        // 2. 构造共享 ctx（懒构造：每条 roleList 自行构建一份，避免 builder 跨线程问题）
        // 3. 解析 sponsor / participant
        List<String> sponsors = new ArrayList<>();
        List<String> participants = new ArrayList<>();
        resolveRoleList(config.get("sponsorList"), "sponsorUserGroup", "sponsor", stepId, starterId, instId, formData, sponsors);
        resolveRoleList(config.get("participantList"), "userGroup", "participants", stepId, starterId, instId, formData, participants);
        // 4. 兜底：两边都空但有 starterId → 用 starter 作为 sponsor
        if (sponsors.isEmpty() && participants.isEmpty() && starterId != null && !starterId.isBlank()) {
            sponsors.add(starterId);
        }
        if (sponsors.isEmpty() && participants.isEmpty()) {
            log.warn("[StepApprover/resolveApprovers] 解析完所有 userGroup 仍无有效审批人: stepId={}", stepId);
            throw WorkflowBusinessException.stepHasNoApprover(stepId);
        }
        log.info("[StepApprover/resolveApprovers] OK: sponsors={}, participants={}", sponsors, participants);
        return new ResolvedApprovers(sponsors, participants);
    }

    /**
     * 解析 sponsorList / participantList 中的每一条配置。
     * <p>为什么注释里有"// 解决什么"而不仅是"// 做什么"：方便后续审计时看懂为什么保留多种字段名 fallback。
     *
     * @param listObj   列表对象（可能是 List 或 null）
     * @param groupKey  userGroup 字段名（sponsorUserGroup / userGroup / partnerUserGroup）
     * @param userKey   用户列表字段名（sponsor / userList / participants）
     */
    @SuppressWarnings("unchecked")
    private void resolveRoleList(Object listObj, String groupKey, String userKey,
                                 String stepId, String starterId, String instId, Map<String, Object> formData,
                                 List<String> outList) {
        if (!(listObj instanceof List<?> list)) return;
        for (Object item : list) {
            if (!(item instanceof Map<?, ?> map)) continue;
            // 从多个候选字段名取 userGroup（兼容新旧数据）
            String userGroup = strVal(map.get(groupKey));
            if (userGroup == null || userGroup.isBlank()) {
                userGroup = strVal(map.get("userGroup"));
            }
            if (userGroup == null || userGroup.isBlank()) continue;
            // 从多个候选字段名取 userList
            Object userArr = map.get(userKey);
            if (userArr == null) {
                userArr = map.get("userList");
            }
            if (userArr == null) continue;
            // 1) "user" 直接取值
            if ("user".equalsIgnoreCase(userGroup)) {
                extractUserIdsTo(userArr, outList);
                continue;
            }
            // 2) "flowStarter" 直接拿 starter
            if ("flowStarter".equalsIgnoreCase(userGroup)) {
                if (starterId != null && !starterId.isBlank()) {
                    outList.add(starterId);
                }
                continue;
            }
            // 3) 其它类型委派 UserResolveAppService
            try {
                UserResolveContext ctx = UserResolveContext.builder()
                        .instId(instId)
                        .stepId(stepId)
                        .starterId(starterId)
                        .currentUserId(starterId)
                        .formData(formData)
                        .userIds(extractRawIds(userArr))
                        .deptIds(extractRawIds(userArr))
                        .build();
                List<String> resolved = userResolveAppService.resolve(userGroup, ctx);
                if (resolved != null && !resolved.isEmpty()) {
                    outList.addAll(resolved);
                }
            } catch (Exception e) {
                log.warn("[StepApprover/resolveRoleList] 解析失败: userGroup={}, err={}", userGroup, e.getMessage());
            }
        }
    }

    private static String strVal(Object v) {
        if (v == null) return null;
        String s = String.valueOf(v);
        return s.isBlank() ? null : s;
    }

    /**
     * 从 userList 数组提取每个 map 的 id 字段，转为 String 列表。
     */
    private static void extractUserIdsTo(Object userArr, List<String> out) {
        if (userArr instanceof List<?> arr) {
            for (Object o : arr) {
                if (o instanceof Map<?, ?> m) {
                    Object uid = m.get("userId");
                    if (uid == null) uid = m.get("id");
                    if (uid != null) {
                        String s = String.valueOf(uid);
                        if (!s.isBlank()) out.add(s);
                    }
                } else if (o != null) {
                    String s = String.valueOf(o);
                    if (!s.isBlank()) out.add(s);
                }
            }
        }
    }

    /** 专给 UserResolveContext 用的纯 id 列表（可能含 deptId/userId 混用，由后续 type 派生决定） */
    private static List<String> extractRawIds(Object userArr) {
        if (userArr instanceof List<?> arr) {
            List<String> out = new ArrayList<>(arr.size());
            for (Object o : arr) {
                out.add(String.valueOf(o));
            }
            return out;
        }
        return Collections.emptyList();
    }

    /**
     * 20260805-P0-fix (#23)：解析后的"实际可用用户"结果。
     */
    public record ResolvedApprovers(List<String> sponsorUsers, List<String> participantUsers) {
        public boolean isEmpty() {
            return sponsorUsers.isEmpty() && participantUsers.isEmpty();
        }
        public List<String> all() {
            List<String> merged = new ArrayList<>(sponsorUsers.size() + participantUsers.size());
            merged.addAll(sponsorUsers);
            merged.addAll(participantUsers);
            return merged.stream().distinct().collect(java.util.stream.Collectors.toList());
        }
    }

    /**
     * 解析某条 sponsor/participant 项中的"用户 ID 数组"。
     * <p>userConfig 中单条形如：
     * <pre>
     * {
     *   "sponsorUserGroup": "user",        // user / dept / role
     *   "sponsor": [ {"id":"u1"}, ... ]   // 或字符串数组
     * }
     * </pre>
     * 本方法抽出 {@code sponsor} 数组中所有 id（Object 形态），返回字符串列表。
     */
    public List<String> extractUserIds(Object listItem) {
        if (!(listItem instanceof Map<?, ?> map)) return Collections.emptyList();
        Object ids = map.get("sponsor");
        if (ids == null) {
            // participant 项的 key 叫 participant
            ids = map.get("participant");
        }
        if (ids == null) return Collections.emptyList();
        return collectIds(ids);
    }

    /**
     * 把 {@code userConfig.${fieldName}} 的值（数组或单值）中的 id 收集为字符串列表。
     * <p>支持形态：
     * <ul>
     *   <li>{@code [{"id":"u1"},{"id":"u2"}]}</li>
     *   <li>{@code ["u1","u2"]}</li>
     *   <li>{@code {"id":"u1"}}</li>
     * </ul>
     */
    public List<String> collectIds(Object ids) {
        List<String> out = new ArrayList<>();
        if (ids instanceof List<?> list) {
            for (Object item : list) {
                extractId(item, out);
            }
        } else {
            extractId(ids, out);
        }
        return out;
    }

    private void extractId(Object item, List<String> out) {
        if (item == null) return;
        if (item instanceof Map<?, ?> m) {
            Object id = m.get("id");
            if (id != null) out.add(String.valueOf(id));
        } else {
            out.add(String.valueOf(item));
        }
    }

    @SuppressWarnings("unchecked")
    private List<Object> asList(Object o) {
        if (o == null) return Collections.emptyList();
        if (o instanceof List<?> l) return (List<Object>) l;
        return Collections.emptyList();
    }

    /**
     * 解析后的审批人引用。
     * <p>sponsorRefs 主办人列表项；participantRefs 经办人列表项。
     * 两组列表是 "userConfig 中的原始条目"，每条还需调用
     * {@link #extractUserIds(Object)} 拿到用户 ID。
     */
    public record ApproverRefs(List<Object> sponsorRefs, List<Object> participantRefs) {

        public boolean isEmpty() {
            return sponsorRefs.isEmpty() && participantRefs.isEmpty();
        }
    }
}