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
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 周期性预约模板。
 * 20261007-chenweihua：与运行域 {@code submitRecurring} 的一次性展开不同，
 * 本表是「模板持久化 + 每日补齐」——把规则存下来，由任务每天把当天该生成的期次补上。
 *
 * <p><b>为什么不是一次性展开 60 期全建单</b>：一次性展开会让用户三周前约的保洁
 * 在两周前就全部生成订单，这些订单会被派单、被考核、被超时预警，
 * 而其中大半用户其实早就改主意了。更糟的是用户会收到几十条确认短信。
 * 每日补齐只生成「临近的那一期」，用户随时可以改主意，改了只影响没生成的部分。
 *
 * <p><b>频次与运行域冻结契约一致</b>：{@code daily / weekly / monthly} 三值。
 * 手册 P2-25 原写的 {@code spec_week} 在代码与 DDL 中均无对应，
 * 且运行域 {@code RecurringSubmitCmd} 已冻结为 daily/weekly/monthly，
 * 此处以已冻结契约为准（若按手册写 spec_week，前后端会对不上）。
 *
 * <p><b>month_days 存在但 freq 不含 monthly 的矛盾已处理</b>：DDL 有 month_days 列，
 * 而 daily/weekly 都不需要它，说明设计意图包含 monthly，故取值集合含 monthly。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_recurring_template")
public class FeRsvRecurringTemplate implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String name;

    /** 关联服务，必填：周期预约脱离服务没有意义 */
    private Long serviceId;

    /** 关联资源，可空（不指定固定资源的预约） */
    private Long resourceId;

    /**
     * 频次：daily / weekly / monthly。
     * weekly 看 week_days，monthly 看 month_days，daily 两个都忽略。
     */
    private String freq;

    /**
     * 生效星期 JSON，如 {@code [1,3,5]} 表示周一三五（ISO：1=周一，7=周日）。
     */
    @TableField(typeHandler = JsonbTypeHandler.class)
    private String weekDays;

    /** 生效日 JSON，如 {@code [1,15]}；31 号落在短月时收口到当月最后一天 */
    @TableField(typeHandler = JsonbTypeHandler.class)
    private String monthDays;

    /**
     * 重复次数，0 表示按 end_date 截止。
     * 与 end_date 同时给时取较早到达者——用户既给了次数又给了截止日，
     * 任何一方到达都该停，否则用户设的次数会因为「反正还没到截止日」被无视。
     */
    private Integer repeatCount;

    private LocalDateTime startDate;

    /** 截止日期，可空 */
    private LocalDateTime endDate;

    /**
     * 基准时段规则：生成子单时按它的时段规则挑时段。
     * 存规则而不是存单个 slot_id，否则模板只能复刻一个固定时间点，
     * 无法表达「每周一三五都约 9 点的那一档」。
     */
    private Long baseSlotRuleId;

    /** 申请方类型，与 BizFormEnum 的口径一致 */
    private String applicantType;

    private Long applicantUserId;

    /** 外部申请人 ID，applicant_type=external 时用 */
    private Long externalId;

    /**
     * 子单时段冲突时是否跳过：1 跳过继续 / 0 整体失败。
     * 默认跳过更符合「能约几期算几期」的直觉——整体失败会让用户改一个日期后全部重来。
     */
    private String skipConflict;

    /**
     * 最后生成日期。
     * 落库而非放内存：多实例部署时每个实例各生成一次，同一天会补出重复子单；
     * 且每日补齐任务靠它做幂等，重启后也不该把当天重复跑一遍。
     */
    private LocalDate lastGenerateDate;

    private String status;

    private String remark;

    /** 逻辑删除标记，不加 @TableLogic，理由同 FeRsvService#delFlag */
    private String delFlag;

    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}