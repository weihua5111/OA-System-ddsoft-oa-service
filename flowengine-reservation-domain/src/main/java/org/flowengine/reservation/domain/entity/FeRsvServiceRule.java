package org.flowengine.reservation.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.common.mybatis.handler.JsonbTypeHandler;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 服务规则（预约/取消/改约/爽约/候补的阈值配置）。
 * 20261007-chenweihua：对应 fe_rsv_service_rule。
 *
 * <p><b>一条服务可配多条，按资源覆盖</b>：resource_id 为空是服务级默认规则，
 * 有值则是该资源（如某位医生）的覆盖规则。判定时先找资源级、找不到回落服务级——
 * 「全院统一提前 2 小时，但某专家可放宽到 1 小时」这类需求靠这层覆盖表达，
 * 不必为每种例外复制一份完整服务配置。
 *
 * <p><b>零值语义统一为「不限」而非「禁止」</b>：max_per_user_day / quantity_max 等
 * 字段默认 0，含义是"不限制次数/数量"而不是"一次都不许约"。
 * 业务上的"禁止"由开关字段（waitlist_enabled / checkin_enabled）表达。
 * 这样服务端只需判 >0，配置端也不必为"不限"单独造一个魔法值。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_service_rule")
public class FeRsvServiceRule implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long serviceId;

    /** 为空=服务级默认规则；有值=该资源的覆盖规则 */
    private Long resourceId;

    // ===== 预约规则 =====

    /** 提前期（分钟）：最早可约到多久之后。防「上一秒约下一秒」，给服务方留准备时间 */
    private Integer leadTimeMin;

    /** 预约窗口（天）：最远可约到多少天后。防止把一年后的号放出来，号池随时间滚动生成 */
    private Integer bookWindowDays;

    // ===== 取消规则 =====

    /** 取消时限（分钟）：距开始时间不足此值不允许取消，否则计爽约 */
    private Integer cancelBeforeMinutes;

    /** 开始后是否仍允许取消（如误点到场后的补救） */
    private String allowCancelAfterStart;

    // ===== 改约规则 =====

    /** 改约总开关 */
    private String allowReschedule;

    /**
     * 可改约字段集（逗号分隔，如 time,resource）。
     * 用 varchar 而非独立关联表：改约字段是有限几个枚举值的集合，
     * 只在改约时一次性读取做「白名单过滤」，不需要按字段反查订单。
     */
    private String rescheduleFields;

    /** 改约截止时间（分钟）：距开始不足此值不允许改约 */
    private Integer rescheduleDeadlineMin;

    /** 改约次数上限，防无限改约刷单 */
    private Integer rescheduleLimit;

    /** 重复预约限制口径：same_slot 同场次 / same_service 同服务 / none 不限 */
    private String repeatLimitType;

    // ===== 频次与数量限制（0=不限）=====

    /** 每人每天最多预约单数 */
    private Integer maxPerUserDay;

    /** 每人每周最多预约单数 */
    private Integer maxPerUserWeek;

    /** 每人最多同时进行中的预约单数，防「预约后不到场又一直挂着占位」 */
    private Integer maxPendingPerUser;

    /** 单次预约数量上限（如团体预约最多 10 人） */
    private Integer quantityMax;

    // ===== 候补（等待有人取消腾出名额）=====

    /** 候补开关 */
    private String waitlistEnabled;

    /** 候补转正确认时限（分钟）：有人取消后需在此时限内确认，否则名额释放给下一位 */
    private Integer waitlistConfirmMin;

    /** 超额预约数：允许超卖的名额数，仅对高价值资源（如VIP时段）开放 */
    private Integer overbookCount;

    /** 名额锁定时长（分钟）：下单未支付时锁定名额的时限，超时自动释放 */
    private Integer holdMinutes;

    // ===== 签到 =====

    /** 签到开关 */
    private String checkinEnabled;

    /** 签到方式：qrcode 二维码 / manual 人工核销 */
    private String checkinMode;

    /** 可提前签到（分钟）：早于开始多少分钟可签到 */
    private Integer checkinBeforeMin;

    /** 可延后签到（分钟）：晚于开始多少分钟仍可签到 */
    private Integer checkinAfterMin;

    // ===== 爽约与黑名单 =====

    /** 爽约次数阈值，超过即进入黑名单 */
    private Integer noshowLimit;

    /** 爽约统计周期（天）：滚动窗口，只看此周期内的爽约 */
    private Integer noshowPeriodDays;

    /** 黑名单时长（天） */
    private Integer blacklistDays;

    /** 黑名单开关：关闭后爽约只记录不拦截（如内部员工） */
    private String isBlacklistEnabled;

    /** 服务过期策略：requeue 重排末位 / void 作废 / reschedule 改约 */
    private String passedPolicy;

    // ===== 时段生成 =====

    /** 提前生成天数：提前几天把时段铺到库存表。滚动生成避免一次性铺满全周期 */
    private Integer genAheadDays;

    /**
     * 提醒配置 JSON：预约成功/即将开始/爽约等节点的提醒渠道与提前量。
     * 落 jsonb 因为结构随渠道演进（站内信/短信/邮件各自参数不同），
     * 且只在生成提醒任务的瞬间读取一次。
     */
    @TableField(typeHandler = JsonbTypeHandler.class)
    private String reminderConfig;

    /**
     * 逻辑删除标记。不加 @TableLogic，理由同 FeRsvService#delFlag。
     */
    private String delFlag;

    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}
