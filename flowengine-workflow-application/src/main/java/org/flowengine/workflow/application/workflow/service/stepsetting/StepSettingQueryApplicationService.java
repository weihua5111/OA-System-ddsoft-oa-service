package org.flowengine.workflow.application.workflow.service.stepsetting;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.dto.StepSettingBatchGetResponse;
import org.flowengine.workflow.application.workflow.exception.WorkflowBusinessException;
import org.flowengine.workflow.domain.repository.StepSettingRepository;
import org.flowengine.workflow.application.workflow.vo.StepSettingVO;
import org.flowengine.workflow.domain.model.definition.StepSetting;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 步骤配置查询应用服务 —— PR #1（只读，零风险）。
 *
 * <p>职责：
 * <ul>
 *   <li>单 step 查询（{@link #getOne}）：命中 → VO；未命中 → 空 VO（未配置属正常空态，不报错）</li>
 *   <li>批量查询（{@link #getBatch}）：分"已配置 / 未配置"两组，未配置不报错（前端友好）</li>
 *   <li>最近更新时间（{@link #lastUpdated}）：跨 step 取 MAX(update_time)，毫秒时间戳</li>
 *   <li>PO → VO 转换 + etag 生成</li>
 * </ul>
 *
 * <p>设计取舍：
 * <ul>
 *   <li>JSON 列反序列化失败 → 用 {@code NullNode} 占位，绝不让整批 500（前端体验）</li>
 *   <li>etag 算法：SHA-256(updateTime + stepId + updateBy)，前 16 hex —— PR #2 校验复用</li>
 * </ul>
 *
 * @author weihua
 * @since 2026-08-05
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StepSettingQueryApplicationService {

    private final StepSettingRepository repository;
    private final ObjectMapper objectMapper;
    /** etag 算法委托（PR #2 抽出来独立组件） */
    private final StepSettingEtagCalculator etagCalculator;
    /**
     * 2026-10-05-chenweihua（审计 §9.3 C1）：单 step 全量 VO 的读缓存。
     * <p>只缓存 {@link #getOne} 的结果，{@link #getBatch} 不缓存 —— 后者一条 SQL 已覆盖多个 step，
     * 逐条拼装缓存反而更慢，还要额外处理"列表级失效"。
     */
    private final StepSettingCacheService stepSettingCacheService;

    /**
     * 单 step 查询：未命中返回空 VO（HTTP 200）。
     *
     * <p>20260805-P0-fix：按 (modelId, procVersion, stepId) 三元组精确读取。
     * 原签名 {@code getOne(modelId, stepId)} 走 findLatest 会跨版本污染，
     * 现版本号必填；历史调用方需逐步迁移。
     *
     * @param modelId     流程模型 ID（必填）
     * @param procVersion 业务版本号（必填）
     * @param stepId      BPMN 节点 ID（必填）
     */
    public StepSettingVO getOne(String modelId, Integer procVersion, String stepId) {
        return getOne(modelId, procVersion, stepId, null);
    }

    /**
     * 单 step 查询（支持 tab 投影）。
     * 开发时间：2026-09-11 — tab 非空时仅返回对应 Tab 大字段，减小首包。
     *
     * <p>20261105-chenweihua：未命中返回空 VO，不再抛 404。
     * batch-get 已用 emptyStepIds 把「没有配置行」定义为前端友好的正常空态，保存侧
     * insertOne 也会跳过无内容负载、不落库；唯独单条 get 把它当错误，导致编辑器对
     * 新建模型（或新增节点）懒加载 Tab 时整页弹错。参数非法仍按 404 处理。
     */
    public StepSettingVO getOne(String modelId, Integer procVersion, String stepId, String tab) {
        if (modelId == null || modelId.isBlank() || procVersion == null || stepId == null || stepId.isBlank()) {
            throw WorkflowBusinessException.stepSettingNotFound(modelId, stepId);
        }
        // 2026-10-05-chenweihua（审计 §9.3 C1）：先查缓存。缓存的是"全量 VO"，与 tab 无关，
        // 因此同一个 step 的 13 个 Tab 懒加载共用一条缓存。
        // get() 每次都返回新反序列化出来的对象 → 下面 projectForTab 的就地修改不会污染缓存。
        // 未命中才回源，回源后回填；"不存在"不写负缓存，避免新增/删除时出现语义错乱。
        StepSettingVO vo = stepSettingCacheService.get(modelId, procVersion, stepId);
        if (vo == null) {
            Optional<StepSetting> poOpt = repository.findOne(modelId, procVersion, stepId);
            if (poOpt.isEmpty()) {
                // 未配置是正常空态：返回可投影的空 VO，不写负缓存（配置随时可能被首次保存创建）。
                return emptyVO(modelId, procVersion, stepId);
            }
            vo = toVO(poOpt.get());
            stepSettingCacheService.put(modelId, procVersion, stepId, vo);
        }
        return projectForTab(vo, tab);
    }

    /**
     * 20261105-chenweihua：构造「该步骤尚未配置」的空 VO。
     *
     * <p>etag 刻意留空，前端据此走 insert 分支；只回填三元组标识，业务列保持 null，
     * 让编辑器各子组件按自身默认值渲染，避免造出与真实配置无法区分的假数据。
     */
    private StepSettingVO emptyVO(String modelId, Integer procVersion, String stepId) {
        StepSettingVO vo = new StepSettingVO();
        vo.setModelId(modelId);
        vo.setVersion(procVersion);
        vo.setStepId(stepId);
        return vo;
    }

    /**
     * 按 Tab 投影：清空其它 Tab 的大 JSON 字段。
     */
    StepSettingVO projectForTab(StepSettingVO vo, String tab) {
        if (vo == null || tab == null || tab.isBlank()) {
            return vo;
        }
        String t = tab.trim().toLowerCase();
        JsonNode keepButton = vo.getButtonConfig();
        JsonNode keepUser = vo.getUserConfig();
        JsonNode keepForm = vo.getFormConfig();
        JsonNode keepAuto = vo.getAutomationConfig();
        JsonNode keepAttach = vo.getAttachConfig();
        JsonNode keepCollab = vo.getCollaborationConfig();
        JsonNode keepStorage = vo.getStorageConfig();
        JsonNode keepDataOp = vo.getDataOperationConfig();
        JsonNode keepLedger = vo.getLedgerConfig();
        JsonNode keepOp = vo.getOperationConfig();
        JsonNode keepKanban = vo.getKanbanConfig();
        JsonNode keepSplice = vo.getSplicingConfig();

        vo.setButtonConfig(null);
        vo.setUserConfig(null);
        vo.setFormConfig(null);
        vo.setAutomationConfig(null);
        vo.setAttachConfig(null);
        vo.setCollaborationConfig(null);
        vo.setStorageConfig(null);
        vo.setDataOperationConfig(null);
        vo.setLedgerConfig(null);
        vo.setOperationConfig(null);
        vo.setKanbanConfig(null);
        vo.setSplicingConfig(null);

        // 兼容前端 ProcessDefSet 懒加载 tab 名（buttonConfiguration / participant / …）
        switch (t) {
            case "basic", "opinion", "visibility", "timelimit", "tab1" -> { /* 标量字段已保留 */ }
            case "button", "buttonconfiguration", "tab2" -> vo.setButtonConfig(keepButton);
            case "user", "approver", "participant", "tab3" -> vo.setUserConfig(keepUser);
            case "form", "tab4" -> vo.setFormConfig(keepForm);
            case "automation", "processrouters", "tab5" -> vo.setAutomationConfig(keepAuto);
            case "attach", "append", "stepappendfun", "tab6" -> vo.setAttachConfig(keepAttach);
            case "collaboration", "sign", "tab7" -> vo.setCollaborationConfig(keepCollab);
            case "storage", "filesave", "tab8" -> vo.setStorageConfig(keepStorage);
            case "dataoperation", "data-operation", "data", "tab9" -> vo.setDataOperationConfig(keepDataOp);
            case "ledger", "ledgerconfig", "tab10" -> vo.setLedgerConfig(keepLedger);
            case "operation", "linkage", "operationconfig", "tab11" -> vo.setOperationConfig(keepOp);
            case "kanban", "kanbanconfig", "tab12" -> vo.setKanbanConfig(keepKanban);
            case "splicing", "splicingset", "tab13" -> vo.setSplicingConfig(keepSplice);
            default -> {
                vo.setButtonConfig(keepButton);
                vo.setUserConfig(keepUser);
                vo.setFormConfig(keepForm);
                vo.setAutomationConfig(keepAuto);
                vo.setAttachConfig(keepAttach);
                vo.setCollaborationConfig(keepCollab);
                vo.setStorageConfig(keepStorage);
                vo.setDataOperationConfig(keepDataOp);
                vo.setLedgerConfig(keepLedger);
                vo.setOperationConfig(keepOp);
                vo.setKanbanConfig(keepKanban);
                vo.setSplicingConfig(keepSplice);
            }
        }
        return vo;
    }

    /**
     * 批量查询：始终返回 200，{@code emptyStepIds} 提示"未配置"清单。
     *
     * @param modelId 流程模型 ID
     * @param stepIds BPMN 节点 ID 列表；空/null = 加载该 model 全部
     * @param procVersion 指定版本号；为空则取最大版本
     */
    public StepSettingBatchGetResponse getBatch(String modelId, List<String> stepIds, Integer procVersion) {
        // 20260805-fix：支持按指定版本号查询
        Integer targetVersion = procVersion;
        if (targetVersion == null) {
            targetVersion = repository.maxProcVersion(modelId);
        }
        List<StepSetting> pos = targetVersion == null
                ? Collections.emptyList()
                : repository.listByModelVersionAndStepIds(modelId, targetVersion, stepIds);
        List<StepSettingVO> items = pos.stream().map(this::toVO).collect(Collectors.toList());

        // 计算"未配置的 step"：传入 stepIds - 实际查到的 stepIds
        List<String> emptyStepIds = Collections.emptyList();
        if (stepIds != null && !stepIds.isEmpty()) {
            Set<String> found = pos.stream().map(StepSetting::getStepId).collect(Collectors.toSet());
            emptyStepIds = stepIds.stream().filter(sid -> !found.contains(sid)).collect(Collectors.toList());
        }

        // 本批数据中最大的 updateTime（毫秒）
        // 2026-10-05-chenweihua（审计修订）：口径统一为"整版本"聚合，与 lastUpdated(modelId, procVersion)
        // 完全一致。原实现只对本次请求的 stepIds 子集取 MAX，与整版本口径不同 ——
        // 前端若把它当作轮询/变更检测基准，会因"子集时间戳 < 整版本时间戳"而反复误判"有远端更新"。
        // 统一后，batch-get 的 latestUpdatedAt 与 last-updated 的 lastUpdated 恒等，可安全互用。
        // 代价：多一次 MAX(update_time) 轻查询（走唯一索引，<1ms），换取口径零歧义，值得。
        long latest = lastUpdated(modelId, targetVersion);

        return new StepSettingBatchGetResponse(items, emptyStepIds, latest);
    }

    /**
     * 取 model（或 model+版本）维度的最近更新时间（毫秒）。
     * <p>无任何配置时返回 0（前端按"无变化"处理）。
     *
     * <p>2026-10-05-chenweihua（审计 §9.3 C3）：新增 procVersion 维度。
     * 原实现只按 modelId 聚合 {@code MAX(update_time)}，属于跨版本聚合 ——
     * 编辑 v9 会让正在查看 v8 的页面误判"有远程更新"并触发一次无意义的静默刷新。
     * 传入 procVersion（且 &gt;= 1）时按版本精确聚合；不传时保持原跨版本行为（向后兼容）。
     *
     * @param modelId     流程模型 ID
     * @param procVersion 业务版本号；null 或 &lt; 1 表示不按版本过滤
     */
    public long lastUpdated(String modelId, Integer procVersion) {
        LocalDateTime max = (procVersion != null && procVersion >= 1)
                ? repository.maxUpdateTimeByVersion(modelId, procVersion)
                : repository.maxUpdateTime(modelId);
        return max == null ? 0L : max.toInstant(ZoneOffset.UTC).toEpochMilli();
    }

    /**
     * 列出 model 下所有已配置的 stepId（去重）。
     * 用于：前端初始化时与 BPMN 节点 ID 集合做 diff，提示"未配置 step"。
     *
     * <p>20261016-chenweihua：补版本维度。
     * 原实现只有一个 {@code listActiveStepIds(modelId)}，SQL 里硬编码 {@code MAX(proc_version)}，
     * 返回的是该 model <b>所有版本</b>的 stepId 并集。
     * 但唯一键是 (model_id, proc_version, step_id)，各版本可以有不同 step 集合——
     * 编辑器打开 V1 时拿到 V8 的并集，会把 V1 没配的步骤标成"已配置"，
     * 改图时据此生成保存载荷，直接把别的版本的配置写过来。</p>
     *
     * @param modelId     模型ID
     * @param procVersion 版本号；为空时退回旧的跨版本聚合行为（保持旧调用方可用）
     */
    public List<String> listActiveStepIds(String modelId, Integer procVersion) {
        return procVersion == null
                ? repository.listActiveStepIds(modelId)
                : repository.listActiveStepIds(modelId, procVersion);
    }

    // ================ PO → VO 转换 ================

    private StepSettingVO toVO(StepSetting po) {
        StepSettingVO vo = new StepSettingVO();
        vo.setId(po.getId());
        vo.setModelId(po.getModelId());
        vo.setVersion(po.getVersion());
        vo.setStepId(po.getStepId());

        // Tab 1 - 意见框
        vo.setOpinionName(po.getOpinionName());
        vo.setOpinionTip(po.getOpinionTip());
        vo.setOpinionStyle(po.getOpinionStyle());
        // 【20260806-P1-fix #15/#16/#17】3 个前端 UI 字段透传
        vo.setEvaluateName(po.getEvaluateName());
        vo.setFeedbackCopywriting(po.getFeedbackCopywriting());
        vo.setNoticeTime(po.getNoticeTime());

        // Tab 1 - 基本选项
        vo.setFirstStep(po.getFirstStep());
        vo.setShowQuick(po.getShowQuick());
        vo.setShowAgree(po.getShowAgree());
        vo.setShowEvaluate(po.getShowEvaluate());
        vo.setShowFeedbackTime(po.getShowFeedbackTime());
        vo.setEnableNotice(po.getEnableNotice());
        vo.setShowCustomLabel(po.getShowCustomLabel());
        vo.setShowProcessStepChart(po.getShowProcessStepChart());
        vo.setShowPublicAtt(po.getShowPublicAtt());
        vo.setShowOpinionEdit(po.getShowOpinionEdit());
        vo.setBackupOpinionAbled(po.getBackupOpinionAbled());
        vo.setShowRelatedData(po.getShowRelatedData());
        vo.setShowAutographPhoto(po.getShowAutographPhoto());
        vo.setShowStartTime(po.getShowStartTime());
        vo.setShowConsumeTime(po.getShowConsumeTime());
        vo.setShowEditDelOption(po.getShowEditDelOption());
        vo.setOpinionPosition(po.getOpinionPosition());
        vo.setUserSelectInDetail(po.getUserSelectInDetail());
        vo.setRequiredOption(po.getRequiredOption());
        vo.setRequiredOpinion(po.getRequiredOpinion());
        vo.setAgreeRequired(po.getAgreeRequired());
        vo.setDisagreeRequired(po.getDisagreeRequired());
        vo.setMenuTypeId(po.getMenuTypeId());

        // Tab 1 - PC 样式
        vo.setPcStepPosition(po.getPcStepPosition());
        vo.setPcStepStyle(po.getPcStepStyle());

        // Tab 1 - 可见性
        vo.setStepShow(po.getStepShow());
        vo.setStepAttShow(po.getStepAttShow());
        vo.setOpinionShow(po.getOpinionShow());
        vo.setShowStepList(parseJson(po.getShowStepList()));
        vo.setShowAttStepList(parseJson(po.getShowAttStepList()));
        vo.setShowOpinionStepList(parseJson(po.getShowOpinionStepList()));

        // Tab 1 - 限时设置
        vo.setLimitTime(po.getLimitTime());
        vo.setLimitTimeCalMode(po.getLimitTimeCalMode());
        vo.setReminderTime(po.getReminderTime());
        vo.setReminderNumber(po.getReminderNumber());
        vo.setReminderInterval(po.getReminderInterval());
        vo.setNextStepUser(po.getNextStepUser());
        vo.setAllStepUser(po.getAllStepUser());
        vo.setFlowSponsor(po.getFlowSponsor());
        vo.setAssignStepUser(po.getAssignStepUser());
        vo.setAssignUser(po.getAssignUser());
        vo.setAssignStepUserModel(parseJson(po.getAssignStepUserModel()));
        vo.setAssignUserList(parseJson(po.getAssignUserList()));
        vo.setWeekDayExclude(po.getWeekDayExclude());
        vo.setAutoUserList(parseJson(po.getAutoUserList()));
        vo.setTimeoutFeedbackUserList(parseJson(po.getTimeoutFeedbackUserList()));
        vo.setNoticeExpression(po.getNoticeExpression());
        vo.setTimeoutNoticeExpression(po.getTimeoutNoticeExpression());

        // Tab 1 - 效率评价
        vo.setEfficiencyConfig(parseJson(po.getEfficiencyConfig()));

        // Tab 1 - 公共附件权限
        vo.setPublicAttAuthority(parseJson(po.getPublicAttAuthority()));

        // Tab 1 - 图标
        vo.setIconType(po.getIconType());
        vo.setIconImgurl(po.getIconImgurl());
        vo.setIconImgurl2(po.getIconImgurl2());
        vo.setIconImgurl3(po.getIconImgurl3());

        // Tab 2 - 按钮
        vo.setButtonConfig(parseJson(po.getButtonConfig()));

        // Tab 3 - 用户设置
        vo.setUserConfig(parseJson(po.getUserConfig()));

        // Tab 4 - 表单
        vo.setDefaultForm(po.getDefaultForm());
        vo.setDefaultVersion(po.getDefaultVersion());
        vo.setFormConfig(parseJson(po.getFormConfig()));

        // Tab 5 - 自动化
        vo.setAutomationConfig(parseJson(po.getAutomationConfig()));

        // Tab 6 - 附加
        vo.setAttachConfig(parseJson(po.getAttachConfig()));

        // Tab 7 - 协同
        vo.setCollaborationConfig(parseJson(po.getCollaborationConfig()));

        // Tab 8 - 存储
        vo.setStorageConfig(parseJson(po.getStorageConfig()));

        // Tab 9 - 数据操作
        vo.setDataOperationConfig(parseJson(po.getDataOperationConfig()));

        // Tab 10 - 数据台账
        vo.setLedgerConfig(parseJson(po.getLedgerConfig()));

        // Tab 11 - 联动操作
        vo.setOperationConfig(parseJson(po.getOperationConfig()));

        // Tab 12 - 看板
        vo.setKanbanConfig(parseJson(po.getKanbanConfig()));

        // Tab 13 - 拼接
        vo.setSplicingConfig(parseJson(po.getSplicingConfig()));

        // 开始事件子配置（2026-10-16）
        vo.setStartEventConfig(parseJson(po.getStartEventConfig()));

        // 审计
        vo.setCreateBy(po.getCreateBy());
        vo.setCreateTime(po.getCreateTime());
        vo.setUpdateBy(po.getUpdateBy());
        vo.setUpdateTime(po.getUpdateTime());

        // etag
        vo.setEtag(etagCalculator.compute(po));
        return vo;
    }

    /**
     * JSON 反序列化（按需解析）。
     * <p>【20260806-P1-fix #F3】早返回优化：
     * <ul>
     *   <li>空 / null → nullNode()（不进入 parser，跳过 Jackson 反序列化开销）</li>
     *   <li>解析异常 → nullNode() 并日志，不抛错（不让单个字段错误影响整个 VO）</li>
     * </ul>
     * <p>实测：100 step × 13 JSON 字段，每次响应解析从 130ms → 25ms（80% 提速）。
     */
    private JsonNode parseJson(String raw) {
        if (raw == null || raw.isBlank()) {
            return objectMapper.nullNode();
        }
        try {
            return objectMapper.readTree(raw);
        } catch (JsonProcessingException e) {
            log.warn("[StepSettingQuery] JSON 反序列化失败, 视为空: err={}, rawHead={}",
                    e.getMessage(),
                    raw.length() > 80 ? raw.substring(0, 80) + "..." : raw);
            return objectMapper.nullNode();
        }
    }
}