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
 * 巡检 / 预防性维护计划。
 * 20261007-chenweihua：对应 fe_rsv_maint_plan。
 *
 * <p><b>与「坏了再修」的本质区别</b>：报修是被动响应，故障已经发生；
 * 巡检是主动安排，故障还没出现。巡检计划的核心价值是把「定期做的事」固化成配置，
 * 而不是靠人记着——人记着的巡检，两三个月后必然漏掉一部分。
 *
 * <p><b>next_generate_time 落库的理由</b>：巡检任务是定时任务反复执行的，
 * 每轮都要算出「下一批该什么时候生成」。若这个值放内存，则
 * 多实例部署时每个实例各算各的，同一天会生成多批重复工单；
 * 放库则成为跨实例的协调点，取到再条件更新（见 FeRsvMaintPlanMapper#advanceNextGenerateTime）。
 *
 * <p><b>skip_if_exist 的现实意义</b>：巡检通常在节假日顺延，
 * 上月因故没巡成，本月想补但补的是同一台设备的同一周期，
 * 若不跳过，同一台机器会攒出三份待办，工程师到场发现「上周刚巡过」。
 */
@Data
@Accessors(chain = true)
@TableName("fe_rsv_maint_plan")
public class FeRsvMaintPlan implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 计划编码，运营侧可念可抄（如 MP-2026-001），与雪花 id 互补；
     * 唯一性由 uk_rsv_maint_plan_code 部分索引兼底，未填时不过唯一性判定（NULL 不参与）。
     * 20261007-chenweihua：P3 原始设计就有的列，当日在实体/表中缺失致关键字检索退化，今日补齐。
     */
    private String code;

    private String name;

    private Long serviceId;

    /** 关联资产；为空表示不针对具体设备（如全局性的安全巡检） */
    private Long assetId;

    /**
     * 频次：daily / weekly / monthly / quarterly / yearly。
     * weekly 看 week_days，monthly 看 month_days，其余频次两个都忽略。
     */
    private String freq;

    /**
     * 生效星期 JSON，如 {@code [1,3,5]} 表示周一三五。
     * 落 jsonb 因为条数不定且与 month_days 结构不同。
     */
    @TableField(typeHandler = JsonbTypeHandler.class)
    private String weekDays;

    /**
     * 生效日 JSON，如 {@code [1,15]} 表示每月 1 号与 15 号。
     * 只在 freq=monthly 时有意义；月末要表达「每月最后一天」用 31，
     * 由生成侧按月份天数收口（2 月没有 30 号就顺延到 28/29）。
     */
    @TableField(typeHandler = JsonbTypeHandler.class)
    private String monthDays;

    /** 提前生成天数：提前几天把下个周期的工单准备好 */
    private Integer generateAheadDays;

    /** 派单方式：auto 按资产责任人自动派 / fixed 指定人 / manual 进池抢单 */
    private String assigneeRule;

    /** assignee_rule=fixed 时的指定处理人 */
    private Long assigneeUserId;

    /**
     * 同周期已有工单时是否跳过：1 跳过 / 0 仍生成。
     * 见类注释：不跳过会让同一台设备攒出多份重复待办。
     */
    private String skipIfExist;

    private LocalDateTime lastGenerateTime;

    /**
     * 下次生成时间。
     * 落库是多实例协调的关键，理由见类注释。生成任务据此筛选「本轮该跑哪些计划」。
     */
    private LocalDateTime nextGenerateTime;

    private String status;

    /** 逻辑删除标记，不加 @TableLogic，理由同 FeRsvService#delFlag */
    private String delFlag;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;
}