package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.enums.SubscribeTypeEnum;
import org.flowengine.workflow.domain.gateway.SubscriptionGateway;
import org.flowengine.workflow.domain.model.instance.InstUrge;
import org.flowengine.workflow.domain.model.opinion.Opinion;
import org.flowengine.workflow.domain.model.subscription.WfSubscribe;
import org.flowengine.workflow.domain.repository.InstUrgeRepository;
import org.flowengine.workflow.domain.repository.OpinionRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 外部系统使用（旧接口）应用服务。
 *
 * <p><b>为什么单独建这个类</b>：架构红线 R4 规定「application 层不得依赖 infrastructure 层」，
 * 规范 §1.3 进一步明确「应用层只注入 Repository 接口，出现 {@code *Mapper} 字段即违规」。
 * {@code ExternalUseLegacyController} 原先直接注入 OpinionMapper / InstUrgeMapper /
 * WfSubscribeMapper 三个 infrastructure Mapper 并就地写业务规则，同时触碰 R4 与 §1.3。
 *
 * <p>这些逻辑没有塞进 {@code ExternalUseService}（772 行、已注入 7 个基础设施 Mapper，
 * 再叠加会进一步偏离规范），也不拆成一堆单方法服务；按「旧接口兼容」这一既有聚合边界
 * 单独成类，与 {@code ProcessMonitorLegacyService} 保持同一形态：
 * <b>只注入 domain 端口</b>，不出现任何 {@code *Mapper} / {@code *PO}。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
public class ExternalUseLegacyApplicationService {

    private static final org.slf4j.Logger log =
            org.slf4j.LoggerFactory.getLogger(ExternalUseLegacyApplicationService.class);

    private final OpinionRepository opinionRepository;
    private final InstUrgeRepository instUrgeRepository;
    private final SubscriptionGateway subscriptionGateway;

    /** 旧端订阅类型固定为按流程实例。 */
    private static final String LEGACY_SUBSCRIBE_TYPE = "PROCESS_INST";

    /** 旧端订阅生效状态码（订阅侧写入 / 查询过滤）。 */
    private static final String SUBSCRIBE_STATUS_ACTIVE = "ACTIVE";

    /**
     * 查询实例（或实例+步骤）的评论列表。
     *
     * <p>旧端 /use/getComments 的语义是「评论数据复用意见表」：
     * stepId 为空时查整个实例，非空时收窄到单个步骤。这里保留该二选一口径，
     * 不额外做排序或过滤（排序由 Mapper 侧 SQL 决定）。
     *
     * @param instId 流程实例ID（调用方已校验非空）
     * @param stepId 步骤ID，可为空
     * @return 按旧端字段集组织的评论列表（List 顺序与仓储返回一致）
     */
    public List<Map<String, Object>> listComments(String instId, String stepId) {
        List<Opinion> opinions = (stepId == null || stepId.isBlank())
                ? opinionRepository.findByInstId(instId)
                : opinionRepository.findByInstIdAndStepId(instId, stepId);

        List<Map<String, Object>> list = new ArrayList<>();
        for (Opinion op : opinions) {
            // 用 LinkedHashMap 固定字段顺序，保证旧端返回的 JSON 键序稳定
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("opinionId", op.getOpinionId());
            m.put("instId", op.getInstId());
            m.put("stepId", op.getStepId());
            m.put("userId", op.getUserId());
            m.put("content", op.getContent());
            m.put("opinionType", op.getOpinionType());
            m.put("createTime", op.getCreateTime());
            list.add(m);
        }
        return list;
    }

    /**
     * 添加评论（写入意见表，opinionType 固定 comment）。
     *
     * <p>落库走 {@link OpinionRepository#save}，底层是专门为此表写的 {@code insertOpinion}
     * 自定义 SQL（该表没有 user_id 列，不能走 BaseMapper 的通用 insert），
     * 因此这里只需把 opinionId / instId / userId / content 等业务字段填好。
     *
     * @param instId  流程实例ID（调用方已校验非空）
     * @param content 评论内容（调用方已校验非空）
     * @param userId  评论人，可为空
     * @return 落库后的意见ID
     */
    public String addComment(String instId, String content, String userId) {
        Opinion opinion = new Opinion();
        opinion.setOpinionId(UUID.randomUUID().toString());
        opinion.setInstId(instId);
        opinion.setUserId(userId);
        opinion.setContent(content);
        // opinion_type 在库里是 integer，必须经字符串代码转换后再写
        opinion.setOpinionTypeStr("comment");
        opinion.setCreateTime(LocalDateTime.now());
        opinion.setDelFlag(0);
        // 20261110-chenweihua：同 OpinionApplicationService.addOpinion，租户号必须显式写入，
        // 否则落库为 NULL，多租户查询自动追加 tenant_id 条件后这条评论永远查不出来。
        // 20261110-chenweihua：TenantHelper 返回 String，Opinion.tenantId / tenant_id 列是 Long，需显式转换
        opinion.setTenantId(cn.hutool.core.convert.Convert.toLong(
            org.flowengine.common.tenant.helper.TenantHelper.getTenantIdOrDefault()));

        Opinion saved = opinionRepository.save(opinion);
        log.info("外部旧端添加评论成功: instId={}, opinionId={}", instId, saved.getOpinionId());
        return saved.getOpinionId();
    }

    /**
     * 统计实例维度催办次数。
     *
     * <p>计数逻辑（列表 size）留在应用层：端口只提供列表查询，
     * 不为「查个数」再在端口上维护一条重复语义的 SQL。
     *
     * @param instId 流程实例ID（调用方已校验非空）
     * @return 该实例的催办记录条数
     */
    public int countUrge(String instId) {
        List<InstUrge> urges = instUrgeRepository.findByInstId(instId);
        return urges.size();
    }

    /**
     * 订阅流程状态（旧端 /use/subscribe）。
     *
     * <p><b>并发语义已优于旧实现，不是等价平移</b>：旧实现在 Controller 里裸做
     * 「查 ACTIVE → 没有则 insert」，双击或并发重试会插入两条 ACTIVE 订阅；
     * 这里走 {@link SubscriptionGateway#subscribe}，其实现内部用 PostgreSQL
     * 事务级咨询锁把「查重 + 插入」串行化。对外可观察行为不变（同样返回 subscribeId + status），
     * 只是重复提交不再产生脏数据。
     *
     * @param instId 流程实例ID（调用方已校验非空）
     * @param userId 订阅人（调用方已校验非空）
     * @param type   通知方式，可为空（由网关侧默认 IN_APP）
     * @return subscribeId / status 两项旧端字段
     */
    public Map<String, Object> subscribeInstance(String instId, String userId, String type) {
        // 旧端只订阅流程实例，不绑流程定义，故 procKey/procId/procName 均传 null
        var outcome = subscriptionGateway.subscribe(
                SubscribeTypeEnum.PROCESS_INST,
                null, null, null,
                instId, userId, null,
                type);

        // 复用既有订阅与新建订阅在旧端眼里都是「拿到一个 ACTIVE 的 subscribeId」，回查一次取 status
        WfSubscribe current = subscriptionGateway.findSubscribe(
                userId, SubscribeTypeEnum.PROCESS_INST, null, instId, SUBSCRIBE_STATUS_ACTIVE);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("subscriptionId", outcome.subscribeId());
        result.put("status", current != null ? current.getStatus() : SUBSCRIBE_STATUS_ACTIVE);
        return result;
    }

    /**
     * 按订阅ID取消订阅（旧端 /use/unsubscribe，逻辑取消）。
     *
     * @param subscriptionId 订阅ID（调用方已校验非空）
     * @throws org.flowengine.workflow.domain.service.WorkflowBusinessException 订阅不存在时抛出，保持旧端失败语义
     */
    public void unsubscribeById(String subscriptionId) {
        int affected = subscriptionGateway.cancelSubscribeById(subscriptionId);
        if (affected == 0) {
            throw new org.flowengine.workflow.domain.service.WorkflowBusinessException(
                    "订阅不存在: " + subscriptionId);
        }
    }

    /**
     * 查询用户对某实例的订阅状态（旧端 /use/getSubscription）。
     *
     * <p>status 传 null 是有意的：旧端要能读回 INACTIVE 用于回显「已取消」，
     * 若在这里补 ACTIVE 默认值，被取消过的订阅就会被误报成「未订阅」。
     *
     * @param instId 流程实例ID（调用方已校验非空）
     * @param userId 用户ID（调用方已校验非空）
     * @return instId / userId / subscribed / subscriptionId / status 五项旧端字段
     */
    public Map<String, Object> getSubscriptionStatus(String instId, String userId) {
        WfSubscribe subscribe = subscriptionGateway.findSubscribe(
                userId, SubscribeTypeEnum.PROCESS_INST, null, instId, null);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("instId", instId);
        result.put("userId", userId);
        result.put("subscribed", subscribe != null
                && SUBSCRIBE_STATUS_ACTIVE.equalsIgnoreCase(subscribe.getStatus()));
        result.put("subscriptionId", subscribe != null ? subscribe.getSubscribeId() : null);
        result.put("status", subscribe != null ? subscribe.getStatus() : "NONE");
        return result;
    }
}
