package org.flowengine.reservation.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;

/**
 * 自动派单结果出参。
 * 20261007-chenweihua：P3-7 的 {@code POST /reservation/dispatch/auto} 必须回答
 * 「派给谁了、为什么是他、如果没派出去卡在哪一步」。
 *
 * <p>三态用 {@code outcome} 表达而不是让前端按 providerUserId 是否为空去猜：
 * <ul>
 *   <li>{@code dispatched} —— 已自动派出，providerUserId/strategy/matchReason 有值；</li>
 *   <li>{@code to_pool} —— 无人可派但已进抢单池，前端应提示「已进入抢单池」；</li>
 *   <li>{@code to_manual} —— 无人可派且未开抢单池，前端应提示「需人工派单」。</li>
 * </ul>
 * 若只回一个空 providerUserId，前端只能显示「派单失败」，而运营需要知道的是「接下来该做什么」。
 */
@Data
@Accessors(chain = true)
@Schema(description = "自动派单结果")
public class DispatchResultVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "结果：dispatched 已派出 / to_pool 已进抢单池 / to_manual 转人工")
    private String outcome;

    @Schema(description = "受约人用户主键，outcome=dispatched 时有值")
    private String providerUserId;

    @Schema(description = "受约人姓名")
    private String providerUserName;

    @Schema(description = "命中的派单策略码")
    private String strategy;

    @Schema(description = "命中原因，供工作台解释「为什么派给他」")
    private String matchReason;

    @Schema(description = "抢单池截止时间，outcome=to_pool 时有值")
    private java.time.LocalDateTime grabDeadline;
}
