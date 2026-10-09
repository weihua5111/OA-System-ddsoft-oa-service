package org.flowengine.reservation.domain.entity;

import org.flowengine.common.mybatis.handler.JsonbTypeHandler;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 派单记录。
 * 20261007-chenweihua：一单可被派多次（首派被拒 → 转派 → 再转派），故按 seq 递增留痕，
 * 而不是只记最后一次——「这个单到底被几个人推过」是工作台复盘与 SLA 申诉的唯一依据。
 *
 * <p>hit_trace 存规则链的命中链路（候选、策略、排序依据），
 * 既用于工作台展示「为什么派给他」，也用于规则沙盒预览复用同一套计算。
 */
@Data
@Accessors(chain = true)
public class FeRsvOrderDispatch implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long orderId;

    /** 第几次派单，从 1 开始 */
    private Integer seq;

    private Long ruleId;

    /** 转派时的原受约人，首派为 null */
    private Long fromUserId;

    /** auto 自动 / manual 人工 / claim 抢单 */
    private String dispatchMode;

    /** 命中的策略码，见 DispatchStrategyEnum */
    private String strategy;

    private Long toResourceId;
    private Long toUserId;

    /** 命中链路 JSON，供工作台解释「为什么派给他」。
     * 20261009-audit：列类型为 jsonb，普通 String 字段会被 MyBatis-Plus 按 varchar 绑定，
     * PG 报 "jsonb 但表达式为 character varying"。与 FeRsvCatalog.pack 同款修复：走 JsonbTypeHandler 以 OTHER 绑定。 */
    private String hitTrace;

    private String reason;
    private LocalDateTime dispatchTime;

    /** pending 待接 / accepted 已接 / rejected 已拒 / transferred 已转派 / timeout 超时 */
    private String acceptStatus;

    private LocalDateTime acceptTime;
    private String rejectReason;
}
