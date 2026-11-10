package org.flowengine.okr.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;
import java.time.LocalDate;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 20261010-chenweihua
 * OKR 每周打卡持久化对象（fe_okr_checkin）。
 * 规范 §5.3：表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持纯 POJO。
 *
 * <p>规范 §5.7：主键用雪花 ID（@TableId(type = IdType.ASSIGN_ID)）；
 * 条件查询全走 LambdaQueryWrapper，零 XML、零裸 SQL。
 */
@Data
@Accessors(chain = true)
@TableName("fe_okr_checkin")
public class FeOkrCheckinPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long keyResultId;

    /**
     * 打卡支撑的计划 / 任务。
     * 开发时间：2026-11-10 作者：chenweihua ——「KR 有打卡要关联计划任务」。
     * plan_id 为 NULL 表示只报到 KR（历史数据与无计划 KR 兼容）。
     */
    private Long planId;

    private Long taskId;

    private Long objectiveId;

    private Long cycleId;

    private Integer cycleWeek;

    /** 打卡粒度：week 周打卡 / day 日打卡（库默认 'week'，存量行全部按周卡口径继续生效） */
    private String granularity;

    private LocalDate checkinDate;

    private BigDecimal currentValue;

    private String confidence;

    private String progressDesc;

    private String blockerFlag;

    private Long ownerId;

    private Long deptId;

    private String delFlag;

    private String tenantId;

    private Integer version;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;
}
