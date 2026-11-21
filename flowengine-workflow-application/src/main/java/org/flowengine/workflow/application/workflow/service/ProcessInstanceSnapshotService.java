package org.flowengine.workflow.application.workflow.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.domain.model.definition.StepSetting;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.repository.StepSettingRepository;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

/**
 * 流程结束时的运行时快照。
 *
 * <p>20261016-chenweihua：产品要求「流程结束后流程详情和流程配置都要存快照，
 * 方便流程定义删除、流程实例删除后可溯源时有唯一运行时快照数据在」。</p>
 *
 * <p><b>为什么不复用 {@code WorkflowStartStepApplicationService.persistStartSnapshot}</b>：</p>
 * <ol>
 *   <li>它是 private，且签名与「启动」语义绑定（procId 为 Flowable 的 key:version:deploymentId 形态）；</li>
 *   <li>它的取值来源是 {@code fe_wf_process_definition} 版本表，而该表实测 0 行
 *       （ADR-0010 自己也记录了「版本表空跑」），走它等于什么都不写；</li>
 *   <li>它的幂等条件是「已有值不覆盖」，而结束快照的语义是<b>覆盖冻结</b>，两者相反。</li>
 * </ol>
 * 本类直接聚合 {@code fe_wf_step_setting_legacy}（详情页配置的真实来源），与
 * {@code ProcessInstanceConfigService} 的取数口径保持一致。</p>
 *
 * <p><b>快照格式</b>：沿用 {@code TaskNextStepService} 已在解析的
 * {@code [{"stepId": "...", "doc": {...}}]} 数组结构，不另创格式。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProcessInstanceSnapshotService {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    /**
     * 参与冻结的列。少一列就会在「配置被删后无法还原」上留缺口，
     * 增减前请确认读侧（{@link #loadFrozenSettings}）同步调整。
     */
    private static final String[] SNAPSHOT_SOURCE_FIELDS = {
            "pcStepPosition", "pcStepStyle", "showProcessStepChart", "showPublicAtt", "showOpinionEdit",
            "showRelatedData", "showAutographPhoto", "opinionName", "opinionTip", "opinionStyle",
            "showQuick", "showAgree", "showEvaluate", "requiredOption", "requiredOpinion",
            "agreeRequired", "disagreeRequired", "backupOpinionAbled"
    };

    private final InstInfoRepository instInfoRepository;
    private final StepSettingRepository stepSettingRepository;

    /**
     * 流程实例创建后立即生成快照（只写一次）。
     *
     * <p>20261016-chenweihua：产品要求「新建流程实例后就要产生快照且不可删除，为数据溯源使用」。
     * 此前只在结束时写，导致两个缺口：① 流程在途时配置被改动，结束时冻结的就已经是被改过的版本；
     * ② 实例若以非正常路径终止（管理员终止、取消），根本没有快照可写。</p>
     *
     * <p><b>写一次语义</b>：已有非空快照时直接跳过。启动那一刻的配置就是该实例的起点，
     * 之后再改配置也不应改写它——否则"溯源起点"会被悄悄替换掉。</p>
     *
     * @param instId 流程实例ID
     */
    public void persistStartSnapshot(String instId) {
        writeSnapshot(instId, false);
    }

    /**
     * 流程结束时用最终配置覆盖快照。
     *
     * <p>与启动快照的区别是<b>允许覆盖</b>：流程在途期间管理员可能调整过配置，
     * 结束时冻结的应当是"这个实例实际结束时的样子"，那才是回溯时用户看到的内容。</p>
     *
     * @param instId 流程实例ID
     */
    public void persistEndSnapshot(String instId) {
        writeSnapshot(instId, true);
    }

    /**
     * 写快照的统一实现。
     *
     * @param instId      流程实例ID
     * @param overwrite   true=允许覆盖已有快照；false=已有则跳过
     */
    private void writeSnapshot(String instId, boolean overwrite) {
        try {
            InstInfo instInfo = instInfoRepository.findByInstId(instId).orElse(null);
            if (instInfo == null) {
                log.warn("[快照] 实例不存在，跳过: instId={}", instId);
                return;
            }
            // 写保护：启动快照只在缺失时写。这里刻意<b>不</b>因为"内容相同"而重写，
            // 免得每次启动都产生一条无意义的 UPDATE，掩盖真正需要关注的快照变更。
            if (!overwrite && isPresent(instInfo.getSnapshotStepSettings())) {
                log.debug("[快照] 启动快照已存在，跳过: instId={}", instId);
                return;
            }
            String modelId = resolveModelId(instInfo);
            Integer procVersion = ProcIdVersionResolver.resolve(instInfo.getProcVersion(), instInfo.getProcId());
            if (modelId == null || modelId.isBlank() || procVersion == null) {
                log.error("[快照] 无法定位实例配置版本，跳过: instId={}, modelid={}, procId={}",
                        instId, instInfo.getModelid(), instInfo.getProcId());
                return;
            }
            List<StepSetting> settings = stepSettingRepository.listByModelVersion(modelId, procVersion);
            if (settings == null || settings.isEmpty()) {
                log.error("[快照] 该版本无步骤配置，无可冻结内容: instId={}, modelId={}, procVersion={}",
                        instId, modelId, procVersion);
                return;
            }

            String stepSettingsJson = serializeStepSettings(settings);
            // 单步配置的原始 JSON 直接留档，读侧解析快照时不必再逐字段映射
            String formJson = firstNonBlank(settings, StepSetting::getFormConfig);
            String buttonJson = firstNonBlank(settings, StepSetting::getButtonConfig);

            // 20261016-chenweihua：写保护——绝不用空值覆盖已有快照。
            // updateById 的 NOT_NULL 策略本就跳过 null，但空串会照写进去，
            // 一旦发生，"配置缺失"与"被清空"再也分不开，快照就失去了溯源价值。
            if (!isPresent(stepSettingsJson)) {
                log.error("[快照] 序列化结果为空，保留原快照不动: instId={}", instId);
                return;
            }
            if (isPresent(instInfo.getSnapshotStepSettings()) && !isPresent(stepSettingsJson)) {
                log.error("[快照] 新快照为空但旧快照存在，拒绝覆盖: instId={}", instId);
                return;
            }

            InstInfo update = InstInfo.builder()
                    .id(instInfo.getId())
                    .instId(instId)
                    .snapshotStepSettings(stepSettingsJson)
                    // 已有值时保持原值，不用本次的 null 冲掉
                    .snapshotFormConfig(isPresent(formJson) ? formJson : instInfo.getSnapshotFormConfig())
                    .snapshotButtonConfig(isPresent(buttonJson) ? buttonJson : instInfo.getSnapshotButtonConfig())
                    .snapshotHash(sha256(stepSettingsJson))
                    .build();
            instInfoRepository.updateById(update);

            log.info("[快照] 已{}: instId={}, modelId={}, procVersion={}, steps={}, hash={}",
                    overwrite ? "覆盖冻结" : "首次写入", instId, modelId, procVersion, settings.size(),
                    update.getSnapshotHash());
        } catch (Exception e) {
            log.error("[快照] 写入失败（不影响主流程）: instId={}, error={}", instId, e.getMessage(), e);
        }
    }

    private static boolean isPresent(String value) {
        return value != null && !value.isBlank();
    }

    /**
     * 已结束实例优先从快照还原步骤配置。
     *
     * <p>产品第 7 条「结束后唯一运行时快照数据在」：已结束的流程不应再受配置变更影响，
     * 否则流程定义被改、被删之后，历史实例的详情页内容会跟着变或直接打不开。</p>
     *
     * @param instInfo 流程实例
     * @param procVersion 实例版本号，仅用于日志
     * @return 快照还原出的配置；快照不可用（为空/损坏）返回空列表，由调用方决定回退实时表
     */
    public List<StepSetting> loadFrozenSettings(InstInfo instInfo, Integer procVersion) {
        String raw = instInfo.getSnapshotStepSettings();
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        try {
            JsonNode root = OBJECT_MAPPER.readTree(raw);
            JsonNode array = root != null && root.isArray() ? root : null;
            if (array == null) {
                log.warn("结束快照结构不是数组，按无快照处理: instId={}", instInfo.getInstId());
                return List.of();
            }
            List<StepSetting> result = new ArrayList<>(array.size());
            for (JsonNode node : array) {
                String stepId = node.path("stepId").asText(null);
                JsonNode doc = node.path("doc");
                if (stepId == null || stepId.isBlank() || doc == null || !doc.isObject()) {
                    continue;
                }
                result.add(toStepSetting(stepId, doc));
            }
            return result;
        } catch (Exception e) {
            log.error("结束快照解析失败，按无快照处理: instId={}, error={}", instInfo.getInstId(), e.getMessage());
            return List.of();
        }
    }

    /**
     * 快照 doc → 领域对象。
     *
     * <p>只还原详情页真正会读的字段，不做全字段映射——快照本来就是为了展示与溯源，
     * 人员规则、时限规则等由 {@code TaskNextStepService} 直接读 JSON 处理，不走这里。</p>
     */
    private StepSetting toStepSetting(String stepId, JsonNode doc) {
        return StepSetting.builder()
                .stepId(stepId)
                .pcStepPosition(text(doc, "pcStepPosition"))
                .pcStepStyle(text(doc, "pcStepStyle"))
                .showProcessStepChart(integer(doc, "showProcessStepChart"))
                .showPublicAtt(integer(doc, "showPublicAtt"))
                .showOpinionEdit(integer(doc, "showOpinionEdit"))
                .showRelatedData(integer(doc, "showRelatedData"))
                .showAutographPhoto(integer(doc, "showAutographPhoto"))
                .opinionName(text(doc, "opinionName"))
                .opinionTip(text(doc, "opinionTip"))
                .opinionStyle(text(doc, "opinionStyle"))
                .showQuick(integer(doc, "showQuick"))
                .showAgree(integer(doc, "showAgree"))
                .showEvaluate(integer(doc, "showEvaluate"))
                .requiredOption(integer(doc, "requiredOption"))
                .requiredOpinion(integer(doc, "requiredOpinion"))
                .agreeRequired(integer(doc, "agreeRequired"))
                .disagreeRequired(integer(doc, "disagreeRequired"))
                .backupOpinionAbled(integer(doc, "backupOpinionAbled"))
                .formConfig(text(doc, "formConfig"))
                .buttonConfig(text(doc, "buttonConfig"))
                // 20261121：与写侧对称还原 userConfig，保证办结后详情页的人员规则仍可溯源
                .userConfig(text(doc, "userConfig"))
                // 20261121-chenweihua：D2/D3 与 serializeStepSettings 写侧对称补齐
                .collaborationConfig(text(doc, "collaborationConfig"))
                .automationConfig(text(doc, "automationConfig"))
                .build();
    }

    /** 序列化为 {@code [{"stepId":..., "doc":{...}}]}，与读侧 TaskNextStepService 同构。 */
    private String serializeStepSettings(List<StepSetting> settings) throws Exception {
        ArrayNode root = OBJECT_MAPPER.createArrayNode();
        for (StepSetting setting : settings) {
            ObjectNode doc = OBJECT_MAPPER.createObjectNode();
            for (String field : SNAPSHOT_SOURCE_FIELDS) {
                Object value = readField(setting, field);
                if (value != null) {
                    doc.put(field, String.valueOf(value));
                }
            }
            // formConfig / buttonConfig 本身是 JSON 字符串，原样留档，读侧再解析
            if (setting.getFormConfig() != null) {
                doc.put("formConfig", setting.getFormConfig());
            }
            if (setting.getButtonConfig() != null) {
                doc.put("buttonConfig", setting.getButtonConfig());
            }
            // 20261121-修复：userConfig 是 TaskNextStepService 解析默认主办人/经办人、
            // 审批不弹窗(noDialog)、可自选人员等全部人员规则的【唯一数据源】
            // （见 TaskNextStepService 注释"唯一数据源 = inst_info.snapshot_step_settings.doc.userConfig"）。
            // 此前未序列化该列，导致快照里永远没有 userConfig：步骤配置页配好的主办人
            // 在提交弹窗里显示"暂无默认主办人"，noDialog 也恒为 false。此处原样留档。
            if (setting.getUserConfig() != null) {
                // 20261122-修复：userConfig 在 DB 里是 JSON 字符串，快照里必须以【JSON 对象】落库。
                // 原先 doc.put(String) 会把整段配置存成字符串节点，读侧 path("userConfig")
                // 拿到 TextNode 后 convertValue 失败，人员规则（默认主办人/经办人/不弹窗）
                // 全部为空 —— 提交弹窗恒显示"暂无默认主办人"。
                try {
                    doc.set("userConfig", OBJECT_MAPPER.readTree(setting.getUserConfig()));
                } catch (Exception e) {
                    // 非法 JSON 时原样留档，至少不丢配置
                    doc.put("userConfig", setting.getUserConfig());
                }
            }
            // 20261121-chenweihua：D2/D3 补齐协同工作/自动化条件两列（JSON 字符串原样留档），
            // 与 publish 写侧（ProcessVersionApplicationService）保持对称，
            // 否则运行时从快照读不到这两项配置。
            if (setting.getCollaborationConfig() != null) {
                doc.put("collaborationConfig", setting.getCollaborationConfig());
            }
            if (setting.getAutomationConfig() != null) {
                doc.put("automationConfig", setting.getAutomationConfig());
            }
            ObjectNode node = OBJECT_MAPPER.createObjectNode();
            node.put("stepId", setting.getStepId());
            node.set("doc", doc);
            root.add(node);
        }
        return OBJECT_MAPPER.writeValueAsString(root);
    }

    private Object readField(StepSetting setting, String field) {
        return switch (field) {
            case "pcStepPosition" -> setting.getPcStepPosition();
            case "pcStepStyle" -> setting.getPcStepStyle();
            case "showProcessStepChart" -> setting.getShowProcessStepChart();
            case "showPublicAtt" -> setting.getShowPublicAtt();
            case "showOpinionEdit" -> setting.getShowOpinionEdit();
            case "showRelatedData" -> setting.getShowRelatedData();
            case "showAutographPhoto" -> setting.getShowAutographPhoto();
            case "opinionName" -> setting.getOpinionName();
            case "opinionTip" -> setting.getOpinionTip();
            case "opinionStyle" -> setting.getOpinionStyle();
            case "showQuick" -> setting.getShowQuick();
            case "showAgree" -> setting.getShowAgree();
            case "showEvaluate" -> setting.getShowEvaluate();
            case "requiredOption" -> setting.getRequiredOption();
            case "requiredOpinion" -> setting.getRequiredOpinion();
            case "agreeRequired" -> setting.getAgreeRequired();
            case "disagreeRequired" -> setting.getDisagreeRequired();
            case "backupOpinionAbled" -> setting.getBackupOpinionAbled();
            default -> null;
        };
    }

    private String resolveModelId(InstInfo instInfo) {
        if (instInfo.getModelid() != null && !instInfo.getModelid().isBlank()
                && !instInfo.getModelid().contains(":")) {
            return instInfo.getModelid();
        }
        String procId = instInfo.getProcId();
        if (procId != null && procId.contains(":")) {
            return procId.split(":")[0];
        }
        return procId;
    }

    private <T> T firstNonBlank(List<StepSetting> settings,
                                java.util.function.Function<StepSetting, T> getter) {
        for (StepSetting setting : settings) {
            T value = getter.apply(setting);
            if (value != null && !String.valueOf(value).isBlank()) {
                return value;
            }
        }
        return null;
    }

    private static String text(JsonNode doc, String field) {
        JsonNode node = doc.get(field);
        return node == null || node.isNull() ? null : node.asText();
    }

    private static Integer integer(JsonNode doc, String field) {
        JsonNode node = doc.get(field);
        if (node == null || node.isNull() || node.asText().isBlank()) {
            return null;
        }
        try {
            return Integer.parseInt(node.asText().trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String sha256(String content) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(content.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            // 摘要算法在标准库中必然存在，真取不到就返回 null，不伪造
            return null;
        }
    }
}
