package org.flowengine.reservation.domain.valueobject;

import lombok.Builder;
import lombok.Getter;

import java.util.List;

/**
 * 派单规则配置（运行域视角）。
 * 20261007-chenweihua：对应 fe_rsv_dispatch_rule，由配置域装配后交给 {@code DispatchEngine}。
 *
 * <p>与 {@link ServiceBookingProfile} 分开的原因：派单规则是<b>服务级可选</b>的，
 * 大量服务（会议室、活动报名）根本没有派单规则。合进服务档案会让这些服务也背上一堆
 * 无意义的 0 值，读代码的人分不清「规则是关的」和「没配规则」。
 */
@Getter
@Builder
public final class DispatchRuleProfile {

    /** none 无派单 / manual 手动 / auto 自动 */
    private final String mode;

    /** 策略码，见 DispatchStrategyEnum */
    private final String strategy;

    /** 能力匹配要求的标签集合，为空表示不筛能力 */
    private final List<String> matchTags;

    /** fixed 策略下的指定资源 */
    private final Long fixedResourceId;

    /** 单个受约人每日承接上限，0 表示不限 */
    private final int maxDailyPerResource;

    /** 派单后等待受约人接单的超时分钟 */
    private final int timeoutMin;

    /** 超时顺延次数上限 */
    private final int deferTimes;

    /** 无人可派时是否进抢单池 */
    private final boolean claimPoolEnabled;

    /** 抢单资格 service 仅本服务 / dept 本部门 / tag 具备标签 */
    private final String claimQualifyRule;

    /** 抢单领取时限（分钟） */
    private final int claimMinutes;

    /** 每人同时可抢上限，0 表示不限 */
    private final int claimMaxPerPerson;

    /** 兜底方式 to_manual 转人工 / to_pool 进抢单池 */
    private final String fallbackMode;

    /** 轮询游标，round_robin 策略用 */
    private final Long cursorValue;

    /** 无派单规则的默认档：手动派单，不进池 */
    public static DispatchRuleProfile none() {
        return DispatchRuleProfile.builder()
            .mode("none")
            .strategy("round_robin")
            .matchTags(List.of())
            .maxDailyPerResource(0)
            .timeoutMin(30)
            .deferTimes(2)
            .claimPoolEnabled(false)
            .claimQualifyRule("service")
            .claimMinutes(5)
            .claimMaxPerPerson(0)
            .fallbackMode("to_manual")
            .build();
    }
}
