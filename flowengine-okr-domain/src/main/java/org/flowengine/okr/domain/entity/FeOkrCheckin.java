package org.flowengine.okr.domain.entity;

import lombok.Data;
import lombok.experimental.Accessors;

import org.flowengine.common.translation.annotation.Translation;
import org.flowengine.common.translation.constant.TransConstant;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 每周打卡记录。
 * 20261010-chenweihua：KR 进度唯一的合法写入口。
 *
 * <p>cycle_week 落库而非按 checkin_date 反算：补卡场景下打卡时间与归属周次必然不一致
 * （周三补上周的卡），反算会把补的卡算进当前周，导致「上周缺卡」的统计永远修不掉。
 *
 * <p>confidence 单独成列而不是从数值推断：「数值在涨但负责人没信心」恰恰是最该被
 * 提前发现的信号，而它与数值方向相反，推断不出来。且信心度<b>不参与考核</b>
 * （方案 §4 M4），只作看板信号。
 */
@Data
@Accessors(chain = true)
public class FeOkrCheckin implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long keyResultId;

    /**
     * 本次打卡支撑的计划；NULL 表示只报到 KR。
     * 开发时间：2026-11-10 作者：chenweihua ——「KR 有打卡要关联计划任务」：
     * 该 KR 一旦上了计划层，打卡就必须报到具体计划，否则「进度到 60%」
     * 依然说不清是哪条计划推进的。无计划的 KR（历史数据）不受影响。
     */
    private Long planId;

    /** 本次打卡支撑的任务，须已关联到 planId；可空 */
    private Long taskId;

    private Long objectiveId;

    private Long cycleId;

    /** 归属第几周，落库。日打卡不占周次格子，恒为 0，见 {@code granularity} */
    private Integer cycleWeek;

    /**
     * 打卡粒度：week 周打卡 / day 日打卡，取值见 {@code CheckinGranularityEnum}。
     * 20261110-chenweihua：同表两口径靠它区分去重规则——周卡按 (KR, 周次) 唯一，
     * 日卡按 (KR, 打卡日期) 唯一；缺了这一列，一张日卡就会把该周的周卡名额占掉。
     */
    private String granularity;

    private LocalDate checkinDate;

    /** 本次打卡后的指标值，回写 KR.currentValue */
    private BigDecimal currentValue;

    /** on_track / at_risk / off_track */
    private String confidence;

    private String progressDesc;

    /** 1 本次打卡同时登记了阻塞项 */
    private String blockerFlag;

    private Long ownerId;

    /** 负责人姓名（展示字段，无表列，由 owner_id 翻译而来，口径见 FeOkrObjective#ownerName） */
    @Translation(type = TransConstant.USER_ID_TO_NICKNAME, mapper = "ownerId")
    private String ownerName;

    private Long deptId;

    private String delFlag;

    private String tenantId;

    private Integer version;

    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}
