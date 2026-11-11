package org.flowengine.workflow.application.workflow.service.stepsetting;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.dto.StepSettingSaveRequest;
import org.flowengine.workflow.application.workflow.dto.StepSettingSaveRequest.StepPayload;
import org.flowengine.workflow.application.workflow.dto.StepSettingSaveResponse;
import org.flowengine.workflow.application.workflow.event.StepSettingChangedEvent;
import org.flowengine.workflow.application.workflow.exception.WorkflowBusinessException;
import org.flowengine.workflow.domain.repository.StepSettingRepository;
import org.flowengine.workflow.domain.model.definition.StepSetting;
import org.flowengine.workflow.domain.model.definition.WorkflowModel;
import org.flowengine.workflow.domain.repository.WorkflowModelRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * 步骤配置写入服务 —— PR #2。
 *
 * <p>保存流程：
 * <pre>
 *   1. 按 modelKey + procVersion 查 fe_wf_model
 *   2. 校验版本冻结（status=draft 才允许写）
 *   3. 对每个 step：
 *      - 已有 (id 非空) → updateById
 *      - 无 id → insertDraft；并发冲突 → 重试一次
 *   4. 事务提交后返回 maxUpdateTime / newEtag
 * </pre>
 *
 * <p>并发控制：
 * <ul>
 *   <li>model 维度 etag 不匹配 → 412 ETAG_MISMATCH（让前端走 diff 合并）</li>
 *   <li>model 维度首次保存 → 传 {@code "*"} 表示"无条件写入"</li>
 * </ul>
 *
 * <p>事务边界：本方法整体一个事务；任一 step 失败 → 全部回滚。
 *
 * @author weihua
 * @since 2026-08-05
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StepSettingCommandApplicationService {

    private final StepSettingRepository stepSettingRepository;
    /** A0-2：model 查询走领域端口，application 层不再感知 infrastructure 持久化类型 */
    private final WorkflowModelRepository workflowModelRepository;
    /** 20260805-P0-fix (#11)：独立事务读取 helper（避 REPEATABLE_READ 不可见） */
    private final StepSettingTxHelper txHelper;
    /** 2026-10-05-chenweihua（审计 §9.3 C1）：读缓存，写成功后精确失效本机对应 step */
    private final StepSettingCacheService stepSettingCacheService;

    /**
     * 20260806-P1-fix (#F2)：Spring 事件发布器。{@link StepSettingChangedEvent} 推送给 SSE 订阅者。
     * <p>可选注入（{@code @Autowired(required=false)}）：让单元测试 / 非 Spring 环境能直接 new。
     */
    @Autowired(required = false)
    private ApplicationEventPublisher applicationEventPublisher;

    /**
     * 批量保存步骤配置。
     *
     * @param request 保存请求
     * @param ifMatch model 维度 etag（首保存可传 {@code "*"}）
     * @return 保存响应（包含 savedStepIds / latestUpdatedAt / newEtag）
     */
    @Transactional(rollbackFor = Exception.class)
    public StepSettingSaveResponse save(StepSettingSaveRequest request, String ifMatch) {
        // 1. 查询 fe_wf_model（兼容：前端可能传数字 ID 或 modelKey 字符串）
        WorkflowModel model;
        String modelKey = request.getModelId();

        if (isNumeric(modelKey)) {
            // 数字 ID → 按 ID 查询
            model = workflowModelRepository.findById(Long.parseLong(modelKey)).orElse(null);
        } else {
            // 字符串 → 当作 modelKey 查询
            if (request.getProcVersion() != null) {
                model = workflowModelRepository.findByModelKeyAndVersion(modelKey, request.getProcVersion()).orElse(null);
            } else {
                model = workflowModelRepository.findLatestByModelKey(modelKey).orElse(null);
            }
        }

        if (model == null) {
            throw WorkflowBusinessException.procVersionNotFound(parseModelId(request.getModelId()), request.getProcVersion());
        }
        // 1.5 校验 procVersion 匹配
        // 20261105-chenweihua：编辑器切版本只改 procVersion，modelId 仍是最新版本那行的 ID，
        // 按 ID 查到的模型行版本必然不匹配。改按 modelKey + 请求版本定位；历史版本的模型行
        // 已被合并时，只要该版本确有步骤配置也允许编辑，仓储层会把物理归属归一到真实 model_id。
        if (request.getProcVersion() != null && !request.getProcVersion().equals(model.getProcVersion())) {
            Optional<WorkflowModel> versionModel = workflowModelRepository
                    .findByModelKeyAndVersion(model.getModelKey(), request.getProcVersion());
            if (versionModel.isPresent()) {
                model = versionModel.get();
            } else if (stepSettingRepository
                    .listByModelVersion(request.getModelId(), request.getProcVersion()).isEmpty()) {
                throw WorkflowBusinessException.procVersionNotFound(
                        parseModelId(request.getModelId()), request.getProcVersion());
            }
        }
        // 2. 步骤配置独立于流程发布状态，任何版本都可编辑
        // 3. etag 校验（model 维度）
        // 20260805-P0-fix (#7)：改为基于 step 表 maxUpdateTime 派生（model 保存时不会更新 model 行）
        String currentServerEtag = computeModelEtag(request.getModelId(), request.getProcVersion());
        if (!matchesEtag(ifMatch, currentServerEtag)) {
            log.info("[StepSetting/save] etag mismatch: client={}, server={}", ifMatch, currentServerEtag);
            throw WorkflowBusinessException.etagMismatch(ifMatch, currentServerEtag);
        }

        // 4. 当前操作人（写入审计字段）
        String operatorId = resolveOperatorId();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);

        // 5. 逐 step 写入
        List<String> saved = new ArrayList<>(request.getSteps().size());
        for (StepPayload payload : request.getSteps()) {
            if (payload.getStepId() == null || payload.getStepId().isBlank()) {
                throw WorkflowBusinessException.bpmnStepNotFound("stepId 为空");
            }
            if (payload.getId() != null) {
                updateOne(request, payload, operatorId, now);
            } else {
                insertOne(request, payload, operatorId, now);
            }
            saved.add(payload.getStepId());
        }

        // 6. 事务提交后：model 维度 update_time 已变，但 model 行本身没 update（写入的是子表）。
        //    所以 latestUpdatedAt 直接用 stepSetting.maxUpdateTime。
        // 【20260806-Bug-#2/#3 修复】：
        //   - 用 maxUpdateTimeByVersion（按 procVersion 精确隔离），不要跨版本聚合
        //   - 局部变量复用，避免重复 SQL 调用（之前同一表达式在三元表达式里写了 2 次 = 2 次 SQL）
        LocalDateTime maxUt = stepSettingRepository.maxUpdateTimeByVersion(request.getModelId(), request.getProcVersion());
        long latest = maxUt == null
                ? now.toInstant(ZoneOffset.UTC).toEpochMilli()
                : maxUt.toInstant(ZoneOffset.UTC).toEpochMilli();
        // 2026-10-05-chenweihua：newEtag 必须是"本次写入后"的真实 etag。
        // 原实现直接复用写前算出的 currentServerEtag —— 但本方法已改写 step 行，写完后该值立即过期；
        // 前端一旦把 newEtag 回传作下次 If-Match，第二次保存必然 412。
        // 故此处按写入后的库状态重算：本事务内已完成写入，MyBatis 写操作会清本地缓存，
        // 此处 SELECT 回查即读到本事务的写入结果，与下一个请求在提交后算出的值一致。
        String newEtag = computeModelEtag(request.getModelId(), request.getProcVersion());
        log.info("[StepSetting/save] OK: modelId={}, procVersion={}, savedCount={}, operator={}",
                request.getModelId(), request.getProcVersion(), saved.size(), operatorId);

        // 20260806-P1-fix (#F2)：保存后推送 SSE change 事件（替换前端 30s 轮询）
        // 【20260806-Bug-#1 修复】必须在事务 AFTER_COMMIT 阶段推送，
        // 否则回滚场景会发出"假变更"事件 → SSE 订阅者拉到旧数据。
        // 用 TransactionSynchronizationManager 注册一个回调钩子（不依赖 Spring 注解）。
        // 2026-10-05-chenweihua（审计 §9.3 C1）：缓存失效与 SSE 推送同处 AFTER_COMMIT，理由见方法注释。
        publishChangeEventAfterCommit(request.getModelId(), request.getProcVersion(), saved);

        return new StepSettingSaveResponse(saved, latest, newEtag);
    }

    /**
     * 【20260806-Bug-#1 修复】注册一个"事务提交后"钩子，用于推送 SSE change 事件 + 失效读缓存。
     *
     * <p>为什么不在方法体内直接 publishEvent / evict：
     * 当前 save() 方法被 {@code @Transactional} 包裹，如果在方法体内执行，
     * <ul>
     *   <li>事件会在事务回滚前发出（如某 step 抛异常）→ 订阅者收到"假变更"通知；</li>
     *   <li>缓存会在提交前被清掉 → 其他实例可能在此刻回源读到"尚未提交的旧值"并把它写回缓存，
     *       造成脏缓存长期驻留（2026-10-05-chenweihua，审计 §9.3 C1）。</li>
     * </ul>
     * <p>实现：用 TransactionSynchronizationManager.registerSynchronization 在
     * AFTER_COMMIT 阶段回调，回滚时两件事都不做。
     * <p>非事务上下文（如单元测试 / 手动调用）则立即执行，避免失效与推送被漏掉。
     *
     * @param modelId      发生变更的 modelId
     * @param procVersion  流程版本号（可为 null）
     * @param savedStepIds 本次 save 涉及的 stepId（用于精确失效缓存）
     */
    private void publishChangeEventAfterCommit(String modelId, Integer procVersion, List<String> savedStepIds) {
        Runnable afterCommitAction = () -> {
            evictStepCache(modelId, procVersion, savedStepIds);
            safePublish(modelId, procVersion);
        };
        if (!org.springframework.transaction.support.TransactionSynchronizationManager.isSynchronizationActive()) {
            // 非事务上下文 → 立即执行（不让事件与失效丢失）
            afterCommitAction.run();
            return;
        }
        org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(
                new org.springframework.transaction.support.TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        afterCommitAction.run();
                    }

                    @Override
                    public void afterCompletion(int status) {
                        // status == STATUS_ROLLED_BACK 时 afterCommit 不会被回调，这里只用于埋点
                        if (status == STATUS_ROLLED_BACK) {
                            log.debug("[StepSetting/save] 事务回滚，跳过 SSE 推送与缓存失效: modelId={}", modelId);
                        }
                    }
                }
        );
    }

    /**
     * 2026-10-05-chenweihua（审计 §9.3 C1）：精确失效本次写入的 step 缓存。
     *
     * <p>粒度做到 (modelId, procVersion, stepId)：写入方本来就知道改了哪些 step，
     * 不需要按版本 SCAN。单条失效失败不影响其余 step（各自 try/catch），
     * 最坏情况由 {@code StepSettingCacheService} 的 60 秒 TTL 兜底。
     *
     * <p>注意：{@code savedStepIds} 里可能含"因无配置内容而被 B3 跳过写入"的 step，
     * 对它做一次 delete 只是多一个 Redis DEL（无副作用），因此不额外区分，保持响应语义不变。
     */
    private void evictStepCache(String modelId, Integer procVersion, List<String> savedStepIds) {
        if (savedStepIds == null || savedStepIds.isEmpty()) {
            return;
        }
        for (String stepId : savedStepIds) {
            try {
                stepSettingCacheService.evict(modelId, procVersion, stepId);
            } catch (Exception ex) {
                log.warn("[StepSetting/save] 缓存失效异常（TTL 兜底）: modelId={}, procVersion={}, stepId={}, err={}",
                        modelId, procVersion, stepId, ex.getMessage());
            }
        }
        // 20261111-chenweihua：同步失效详情页的「步骤布局配置」本机缓存，保证配置一改立即生效。
        // 除本次改动的 step 外，还要清掉按整版本聚合的 "*" 条目（详情页不带 stepId 时走这条 key）。
        try {
            for (String stepId : savedStepIds) {
                stepSettingCacheService.evictLayout(modelId, procVersion, stepId);
            }
            stepSettingCacheService.evictLayout(modelId, procVersion, "*");
        } catch (Exception ex) {
            log.warn("[StepSetting/save] 布局缓存失效异常（TTL 兜底）: modelId={}, procVersion={}, err={}",
                    modelId, procVersion, ex.getMessage());
        }
    }

    private void safePublish(String modelId, Integer procVersion) {
        // 2026-10-05-chenweihua：null 判断从调用方移到这里 —— AFTER_COMMIT 钩子现在还要负责缓存失效，
        // 不能因为"事件发布器缺失"就整体跳过（缓存失效与事件发布相互独立）。
        if (applicationEventPublisher == null) {
            return;
        }
        try {
            applicationEventPublisher.publishEvent(new StepSettingChangedEvent(modelId, procVersion));
        } catch (Exception ex) {
            log.warn("[StepSetting/save] publish change event 失败: err={}", ex.getMessage());
        }
    }

    // ====================== 内部辅助 ======================

    private static final Pattern NUMERIC_PATTERN = Pattern.compile("^-?\\d+$");

    private boolean isNumeric(String str) {
        if (str == null || str.isBlank()) return false;
        return NUMERIC_PATTERN.matcher(str).matches();
    }

    private Long parseModelId(String modelId) {
        if (isNumeric(modelId)) {
            return Long.parseLong(modelId);
        }
        return null;
    }

    /**
     * 更新已有 step。
     * <p>前置条件：etag 已在 save() 外层校验通过；版本冻结也已通过。
     */
    private void updateOne(StepSettingSaveRequest request, StepPayload payload, String operatorId, LocalDateTime now) {
        // PR #5 修复：原 findLatest(null, ...) 永远返回 empty。
        // 这里仅做轻量校验：若 payload.id 为空 → 直接报错让前端走 insert 分支
        if (payload.getId() == null) {
            throw WorkflowBusinessException.stepSettingNotFound(
                    "<未传 id>", payload.getStepId());
        }
        StepSetting po = payloadToPo(payload, operatorId, now);
        po.setId(payload.getId());
        // 【2026-10-16 P0 修复】UPDATE 的 WHERE 已按 (id, model_id, proc_version, step_id) 定位，
        // 四个维度缺一不可：payloadToPo 只写 stepId，model_id / proc_version 在此补齐，
        // 漏任何一个都会让谓词匹配不到行 → 每次保存都抛 STEP_SETTING_NOT_FOUND。
        po.setModelId(request.getModelId());
        // 【20261102-chenweihua】proc_id 恒等于 model_id，不再采信客户端传来的顶层 procId。
        // 原写法 request.getProcId() != null ? getProcId() : getModelId() 有两个问题：
        //  1) 本表的读取路径全部按 (model_id, proc_version, step_id) 定位，mapper 里没有任何
        //     WHERE 用到 proc_id，它的语义只剩 PO 注释写的「冗余，等价于 model_id」；
        //     让客户端决定它的值，等于把一个冗余列变成可控的脏数据来源（与 model 的一致性无保障）。
        //  2) 客户端传什么不可控（前端传的是路由里的 procId），proc_id 列宽 varchar(64)，
        //     超长会直接被 PG 拒绝，再被统一异常处理盖成 500「数据访问异常」。
        // 口径与另两条写路径一致：insertDraft 与 copyFromVersion 都是 proc_id := model_id。
        // 存量 proc_id IS NULL / 不等的行由 db/migration/20261102_step_setting_legacy_proc_id_backfill.sql 归一。
        po.setProcId(request.getModelId());
        po.setStepId(payload.getStepId());
        // 20260806-P1-fix (#12)：procVersion 为版本隔离权威字段。
        // 2026-10-16 起它同时是 UPDATE 的定位谓词，必须非空 —— payloadToPo 从不设置该字段，
        // 故此处恒由请求侧填充，取值口径与 insertOne 完全一致（缺省 1）。
        Integer ver = request.getProcVersion() != null ? request.getProcVersion() : 1;
        po.setProcVersion(ver);
        // version 为历史遗留列：2026-10-16 起 UPDATE 的 SET 不再写它（由请求改写 version
        // 正是本次修复的"行搬运"隐患本身），该列仅 insertDraft 写入，故此处不再同步赋值。
        if (po.getCreateTime() == null) {
            po.setCreateTime(now);
        }
        if (po.getCreateBy() == null) {
            po.setCreateBy(operatorId);
        }
        int rows = stepSettingRepository.updateById(po);
        if (rows == 0) {
            // 2026-10-13：SQL 异常已由适配器抛出，这里 rows==0 只剩一种语义 —— 谓词未命中。
            // 原实现把 payload.getId() 塞进 stepSettingNotFound(modelId, stepId) 的第一个形参，
            // 报出 "modelId=36" 却是主键值，把排查方向直接带偏（实际 modelId 是 19 位雪花 ID）。
            // 改用独立异常，避免再有人把第一个参数当 modelId 读。
            // 2026-10-16：谓词已钉住 (id, model_id, proc_version, step_id)，
            // 故 rows==0 有三种同义情形：id 不存在 / 已软删 / 该 id 不属于请求声明的
            // (model_id, proc_version, step_id) —— 后者正是本次要拦掉的"跨版本行搬运"。
            log.warn("[StepSetting/save] updateById 影响 0 行（主键不存在、已软删，或不属于请求的 model/procVersion/stepId 三元组）: "
                    + "modelId={}, procVersion={}, stepId={}, id={}",
                    request.getModelId(), ver, payload.getStepId(), payload.getId());
            throw WorkflowBusinessException.stepSettingNotFound(
                    String.valueOf(request.getModelId()),
                    payload.getStepId(),
                    "主键 " + payload.getId() + " 不存在、已删除，或不属于本次请求的 (modelId, procVersion, stepId)");
        }
    }

    /**
     * 插入新 step。
     * <p>20260805-P0-fix (#11)：高并发场景下，另一个事务刚提交同 (modelId, procVersion, stepId) 行时，
     * 当前事务（REPEATABLE_READ）下继续走 findOne 看不到该行 → 无法正确转 update。
     * <p>解法：把"是否已存在"判断从当前事务剥离到独立事务（{@code REQUIRES_NEW}），
     * 或者用 {@code SERIALIZABLE} 隔离 + retry。这里取 REQUIRES_NEW 方案（更轻）。
     * <p>并发冲突（其他客户端先一步插入同 (modelId, stepId)） → 重试一次 update 分支。
     */
    private void insertOne(StepSettingSaveRequest request, StepPayload payload, String operatorId, LocalDateTime now) {
        // 2026-10-05-chenweihua：审计 P1-3 —— 前端保存会带上"全部步骤"，其中从未配置过的步骤
        // 其业务字段全为 null；若直接 insertDraft，会为该步骤插入一行"业务列全 NULL"的空行
        // （实测目标版本 v8 的 7 行即此形态），既破坏 emptyStepIds 语义，也徒增 update_time 抖动。
        // 这里在落库前拦截：无任何可持久化内容 → 直接跳过（已有行同样无需被无意义地 update）。
        if (hasNoPersistableValue(payload)) {
            log.debug("[StepSetting/save] 跳过无配置内容的步骤: stepId={}", payload.getStepId());
            return;
        }
        StepSetting po = payloadToPo(payload, operatorId, now);
        po.setModelId(request.getModelId());
        // proc_id := model_id，与 updateOne 同一口径（理由见该处注释），不采信客户端顶层 procId。
        po.setProcId(request.getModelId());
        Integer ver = request.getProcVersion() != null ? request.getProcVersion() : 1;
        // 20260806-P1-fix (#12)：version 与 procVersion 同步，procVersion 为权威字段（ON CONFLICT 唯一索引用）
        po.setVersion(ver);
        po.setProcVersion(ver);
        po.setDelFlag(0);
        po.setCreateTime(now);
        po.setCreateBy(operatorId);
        int rows = stepSettingRepository.insertDraft(po);
        if (rows == 0) {
            // 已存在 → 改走 update 分支
            log.info("[StepSetting/save] insertDraft 0 行，转 update 分支：stepId={}", payload.getStepId());
            // 20260805-P0-fix (#11)：用独立事务查询当前最新提交（避免 REPEATABLE_READ 不可见）
            Optional<StepSetting> existed = txHelper.findOneInNewTx(
                    request.getModelId(),
                    request.getProcVersion() != null ? request.getProcVersion() : 1,
                    payload.getStepId());
            if (existed.isPresent()) {
                payload.setId(existed.get().getId());
                updateOne(request, payload, operatorId, now);
            } else {
                // 极小概率：read 也找不到（理论上不应发生），抛错让前端重试
                throw WorkflowBusinessException.stepSettingNotFound(request.getModelId(), payload.getStepId());
            }
        }
    }

    /**
     * 判定"该 step 负载是否不含任何可持久化内容"时，需要忽略的非业务字段名。
     */
    private static final java.util.Set<String> NON_PERSISTABLE_PAYLOAD_FIELDS =
            java.util.Set.of("id", "stepId", "stepName");

    /**
     * {@link StepPayload} 中参与"内容判空"的实例字段（类加载时一次性解析并缓存）。
     *
     * <p>2026-10-05-chenweihua（审计优化）：原实现每次调用都对 ~80 个字段做
     * {@code getDeclaredFields() + setAccessible + get()}，而 save() 会按"全部步骤"
     * 逐个判断（实测一次保存可达数十次调用）→ 反射开销被放大数十倍。
     * 这里改为类加载期解析一次、保存期只做取值读取，单次保存的反射开销降为 O(0)（仅字段取值）。
     */
    private static final java.lang.reflect.Field[] PERSISTABLE_PAYLOAD_FIELDS = resolvePayloadFields();

    private static java.lang.reflect.Field[] resolvePayloadFields() {
        List<java.lang.reflect.Field> fields = new ArrayList<>();
        for (java.lang.reflect.Field f : StepPayload.class.getDeclaredFields()) {
            if (java.lang.reflect.Modifier.isStatic(f.getModifiers())) {
                continue;
            }
            if (NON_PERSISTABLE_PAYLOAD_FIELDS.contains(f.getName())) {
                continue;
            }
            // 允许读取 private 字段；失败则该字段不参与判空（见 hasNoPersistableValue 的保守兜底）
            try {
                f.setAccessible(true);
                fields.add(f);
            } catch (Exception ignore) {
                // 安全策略禁用 setAccessible → 该字段无法参与判定，交由调用方保守处理
            }
        }
        return fields.toArray(new java.lang.reflect.Field[0]);
    }

    /**
     * 判断该 step 负载是否"不含任何可持久化内容"（除 id / stepId / stepName 外全部字段为 null）。
     *
     * <p>2026-10-05-chenweihua（审计 P1-3）：前端保存按"全部步骤"下发，从未配置过的步骤业务字段全为 null。
     * 只排除三个非持久化字段：
     * <ul>
     *   <li>{@code id} —— 主键，仅用于区分 update / insert 分支，本身不是业务内容</li>
     *   <li>{@code stepId} —— BPMN 节点标识，落库的定位键而非配置内容</li>
     *   <li>{@code stepName} —— 仅审计，insertDraft 不写该列</li>
     * </ul>
     * 全字段穷举而非抽查，可避免"将来新增字段漏判"把真实配置误判为空。
     *
     * @return true = 无内容可落库（调用方应跳过写入）
     */
    private static boolean hasNoPersistableValue(StepPayload p) {
        if (p == null) {
            return true;
        }
        try {
            for (java.lang.reflect.Field f : PERSISTABLE_PAYLOAD_FIELDS) {
                if (f.get(p) != null) {
                    return false;
                }
            }
            return true;
        } catch (Exception e) {
            // 反射取值失败（安全策略等）时不拦：宁可多插一行空行，也不能漏掉真实配置
            return false;
        }
    }

    /**
     * StepPayload → StepSetting（属性名 1:1 对齐）。
     */
    private StepSetting payloadToPo(StepPayload p, String operatorId, LocalDateTime now) {
        StepSetting po = new StepSetting();
        po.setUpdateBy(operatorId);
        po.setUpdateTime(now);
        po.setStepId(p.getStepId());

        po.setOpinionName(p.getOpinionName());
        po.setOpinionTip(p.getOpinionTip());
        po.setOpinionStyle(p.getOpinionStyle());
        // 【20260806-P1-fix #15/#16/#17】3 个前端 UI 字段透传
        po.setEvaluateName(p.getEvaluateName());
        po.setFeedbackCopywriting(p.getFeedbackCopywriting());
        po.setNoticeTime(p.getNoticeTime());
        po.setFirstStep(p.getFirstStep());
        po.setShowQuick(p.getShowQuick());
        po.setShowAgree(p.getShowAgree());
        po.setShowEvaluate(p.getShowEvaluate());
        po.setShowFeedbackTime(p.getShowFeedbackTime());
        po.setEnableNotice(p.getEnableNotice());
        po.setShowCustomLabel(p.getShowCustomLabel());
        po.setShowProcessStepChart(p.getShowProcessStepChart());
        po.setShowPublicAtt(p.getShowPublicAtt());
        po.setShowOpinionEdit(p.getShowOpinionEdit());
        po.setBackupOpinionAbled(p.getBackupOpinionAbled());
        po.setShowRelatedData(p.getShowRelatedData());
        po.setShowAutographPhoto(p.getShowAutographPhoto());
        po.setShowStartTime(p.getShowStartTime());
        po.setShowConsumeTime(p.getShowConsumeTime());
        po.setShowEditDelOption(p.getShowEditDelOption());
        po.setOpinionPosition(p.getOpinionPosition());
        po.setUserSelectInDetail(p.getUserSelectInDetail());
        po.setRequiredOption(p.getRequiredOption());
        po.setRequiredOpinion(p.getRequiredOpinion());
        po.setAgreeRequired(p.getAgreeRequired());
        po.setDisagreeRequired(p.getDisagreeRequired());
        po.setMenuTypeId(p.getMenuTypeId());
        po.setPcStepPosition(p.getPcStepPosition());
        po.setPcStepStyle(p.getPcStepStyle());
        po.setStepShow(p.getStepShow());
        po.setStepAttShow(p.getStepAttShow());
        po.setOpinionShow(p.getOpinionShow());
        po.setShowStepList(p.getShowStepList());
        po.setShowAttStepList(p.getShowAttStepList());
        po.setShowOpinionStepList(p.getShowOpinionStepList());
        po.setLimitTime(p.getLimitTime());
        po.setLimitTimeCalMode(p.getLimitTimeCalMode());
        po.setReminderTime(p.getReminderTime());
        po.setReminderNumber(p.getReminderNumber());
        po.setReminderInterval(p.getReminderInterval());
        po.setNextStepUser(p.getNextStepUser());
        po.setAllStepUser(p.getAllStepUser());
        po.setFlowSponsor(p.getFlowSponsor());
        po.setAssignStepUser(p.getAssignStepUser());
        po.setAssignUser(p.getAssignUser());
        po.setAssignStepUserModel(p.getAssignStepUserModel());
        po.setAssignUserList(p.getAssignUserList());
        po.setWeekDayExclude(p.getWeekDayExclude());
        po.setAutoUserList(p.getAutoUserList());
        po.setTimeoutFeedbackUserList(p.getTimeoutFeedbackUserList());
        po.setNoticeExpression(p.getNoticeExpression());
        po.setTimeoutNoticeExpression(p.getTimeoutNoticeExpression());
        po.setEfficiencyConfig(p.getEfficiencyConfig());
        po.setPublicAttAuthority(p.getPublicAttAuthority());
        po.setIconType(p.getIconType());
        po.setIconImgurl(p.getIconImgurl());
        po.setIconImgurl2(p.getIconImgurl2());
        po.setIconImgurl3(p.getIconImgurl3());
        po.setButtonConfig(blankJsonToNull(p.getButtonConfig()));
        po.setUserConfig(p.getUserConfig());
        po.setDefaultForm(p.getDefaultForm());
        po.setDefaultVersion(p.getDefaultVersion());
        po.setFormConfig(p.getFormConfig());
        po.setAutomationConfig(p.getAutomationConfig());
        po.setAttachConfig(p.getAttachConfig());
        po.setCollaborationConfig(p.getCollaborationConfig());
        po.setStorageConfig(p.getStorageConfig());
        po.setDataOperationConfig(p.getDataOperationConfig());
        po.setLedgerConfig(p.getLedgerConfig());
        po.setOperationConfig(p.getOperationConfig());
        po.setKanbanConfig(p.getKanbanConfig());
        po.setSplicingConfig(p.getSplicingConfig());
        // 【20261016】开始事件子配置整体透传
        po.setStartEventConfig(p.getStartEventConfig());
        return po;
    }

    /**
     * 20261105-chenweihua：空 JSON 对象不等于"清空配置"。
     *
     * <p>编辑器在 Tab 尚未加载完时会把 buttonConfigs[stepKey] 初始化成 {} 并序列化成 "{}"，
     * 而 updateById 用 COALESCE(#{po.buttonConfig}, button_config)，非空即覆盖，
     * 一次全量保存就会把该步骤原有的按钮配置抹掉。空壳值改回 null，让 COALESCE 保留原值；
     * 真正要清空按钮应走显式的删除语义，不靠空对象表达。
     */
    private static String blankJsonToNull(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        return trimmed.isEmpty() || "{}".equals(trimmed) || "[]".equals(trimmed) || "null".equals(trimmed)
                ? null
                : raw;
    }

    /**
     * 把 model 维度 etag 派生为可对照的字符串。
     * <p>20260805-P0-fix (#7)：原版用 {@code model.rev + model.updateTime}，但 step_setting 保存时
     * 不会更新 model 行 → etag 永远不变 → 乐观锁形同虚设。
     * <p>新方案：基于 step 行 MAX(update_time) + 行数 + 全部字段内容摘要派生。
     * 保证任何 step_setting 写入后 etag 必然变化。
     * <p>计算由查到的 step 行驱动：{@code ts + "-" + stepCount + "-" + sha}。
     *
     * <p>【20261102-chenweihua】摘要段 sha 从「只覆盖 stepId 集合」改为「覆盖每行全部字段内容」：
     * <ul>
     *   <li>事实依据：原实现把排序后的 stepId 用逗号拼接后取摘要，因此同一版本内
     *       「改字段值、不改节点增删」时 sha 段完全不变 —— 本窗口实测：往 15 个列写入
     *       最长 50000 字符的内容后，newEtag 仍是 {@code 1793613366391-7-c2bbd51f0407f2a3}，
     *       sha 段与历史值一字不差。</li>
     *   <li>为什么会漏掉并发覆盖：etag 的 ts 段来自 MAX(update_time)，看似能兜住，但它被
     *       {@code toEpochMilli()} 截到毫秒，而库里 update_time 是 {@code timestamp(6)}（微秒）；
     *       同一 model 版本内两次保存在同一毫秒落地（连续快速保存、多 Tab 并发提交、脚本批量写）
     *       时 ts 相同、行数相同、stepId 集合相同 → etag 完全相同，后一个写入方带着旧 etag 也能
     *       通过 If-Match，把前一个写入的内容静默覆盖。任何不触碰 update_time 的写入
     *       （迁移脚本 / DBA 手工 UPDATE / copyFromVersion 复用同一 now）同样不会改变 etag。</li>
     *   <li>改法：行内容直接进入摘要，etag 的敏感性不再依赖时间戳精度与「谁更新了 update_time」。
     *       只有当全表每行的每个字段都完全相同，两次计算才会得到同一个 etag —— 此时第二次写入
     *       是无副作用的幂等覆盖，放行它不是漏判，而是正确语义。</li>
     * </ul>
     *
     * <p>性能：本方法已经 {@code findByModelAndVersion} 全行载入（SELECT *），加列摘要只是在
     * 已驻留内存的对象上做一遍 toString + SHA-256（单次保存调用两次：写前预检 + 写后重算），
     * 相对一次全行查询可忽略。步骤数量与流程节点同量级（数十），配置文本为 KB~百KB 级。
     *
     * <p>兼容性：返回格式仍为 {@code "<ts>-<行数>-<16位hex>"}，前端只把它当不透明 token
     * 回传，不解析内部结构。注意 sha 段算法变化会让「部署前已保存、部署后才提交」的旧 etag
     * 判为不匹配（一次 412），前端 loadConfig 会把 etag 重置为 {@code *}，重载后即恢复。
     */
    private String computeModelEtag(String modelId, Integer procVersion) {
        try {
            java.util.List<StepSetting> all = stepSettingRepository.findByModelAndVersion(modelId, procVersion);
            if (all == null || all.isEmpty()) {
                return "\"empty-" + (modelId == null ? 0 : modelId.hashCode()) + "-" + procVersion + "\"";
            }
            // 找最大 updateTime
            LocalDateTime maxUpdate = all.get(0).getUpdateTime();
            for (StepSetting s : all) {
                if (s.getUpdateTime() != null && (maxUpdate == null || s.getUpdateTime().isAfter(maxUpdate))) {
                    maxUpdate = s.getUpdateTime();
                }
            }
            // 摘要：必须先按 stepId 定序 —— findByModelAndVersion 没有 ORDER BY，
            // 依赖数据库返回顺序会让同一份数据算出不同 etag（进而产生无意义 412）。
            // 复制一份再排序：Repository 返回的 List 在单测里是 List.of(...)（不可变），
            // 就地 sort 会抛 UnsupportedOperationException。
            List<StepSetting> ordered = new ArrayList<>(all);
            ordered.sort(java.util.Comparator.comparing(StepSetting::getStepId,
                    java.util.Comparator.nullsLast(java.util.Comparator.naturalOrder())));
            // 逐行喂给同一个 MessageDigest（而不是先拼成巨串再一次性 digest）：
            // 省掉一份与全表内容等长的临时字符串，行数再多也只有摘要这一份固定开销。
            // StepSetting 是 @Data，toString 覆盖全部列 → 以后加列自动纳入摘要，无需改这里。
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            for (StepSetting s : ordered) {
                md.update(s.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
                // 行间分隔符：没有它，("ab","c") 与 ("a","bc") 会拼出相同字节流
                md.update((byte) '|');
            }
            String sha = shortHex(md.digest());
            long ts = maxUpdate == null ? 0L : maxUpdate.toInstant(ZoneOffset.UTC).toEpochMilli();
            return "\"" + ts + "-" + all.size() + "-" + sha + "\"";
        } catch (Exception e) {
            log.warn("[StepSetting/etag] 计算失败，回退到稳定值: modelId={}, err={}", modelId, e.getMessage());
            return "\"degraded-" + (modelId == null ? 0 : modelId.hashCode()) + "\"";
        }
    }

    /**
     * 取摘要前 8 字节转 16 位小写 hex —— 与原 {@code sha256Short(String)} 输出等长，
     * 保持 etag 的对外形态不变。
     * <p>16 个 hex 字符 = 64 bit 截断：etag 只需区分「同一 model 版本内的相邻两次状态」，
     * 碰撞概率（数十个状态）远低于任何实际风险，且真碰撞的后果只是一次可恢复的 412/误判。
     * <p>SHA-256 是 JDK 必选算法，取不到实例的情况交由调用方 {@code computeModelEtag} 的
     * catch 统一降级，这里不再写本地兜底分支。
     */
    private static String shortHex(byte[] hash) {
        StringBuilder sb = new StringBuilder(16);
        for (int i = 0; i < 8 && i < hash.length; i++) {
            sb.append(String.format("%02x", hash[i]));
        }
        return sb.toString();
    }

    /**
     * etag 匹配：{@code *} 表示无条件；其他按字符串相等比较。
     */
    private boolean matchesEtag(String clientEtag, String serverEtag) {
        if (clientEtag == null || clientEtag.isBlank()) {
            return false;
        }
        if ("*".equals(clientEtag.trim())) {
            return true;
        }
        return clientEtag.trim().equals(serverEtag);
    }

    /**
     * 当前操作人：来自 LoginHelper（兼容 token extra 没填字段的场景，回退到 nickname / username）。
     */
    private String resolveOperatorId() {
        try {
            Object lu = org.flowengine.common.satoken.utils.LoginHelper.getLoginUser();
            if (lu != null) {
                try {
                    java.lang.reflect.Method m = lu.getClass().getMethod("getUserId");
                    Object uid = m.invoke(lu);
                    if (uid != null) {
                        return String.valueOf(uid);
                    }
                } catch (Exception ignore) {
                    // 反射失败，回退
                }
            }
            Object uid = org.flowengine.common.satoken.utils.LoginHelper.getUserId();
            return uid == null ? "system" : String.valueOf(uid);
        } catch (Exception e) {
            log.warn("[StepSetting/save] 获取当前用户失败, 兜底为 system: {}", e.getMessage());
            return "system";
        }
    }
}