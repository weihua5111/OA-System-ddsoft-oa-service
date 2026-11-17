package org.flowengine.hr.domain.payroll.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 薪资项（表 hr_salary_item，V20261117_08）。
 * 20261117-chenweihua：结构行项目（基本工资/岗位工资/绩效工资/加班费/津贴/提成/社保扣款/个税扣款）；
 * amount 为默认金额（元），核算流水线按公式计算项默认 0，实际金额以定薪版本 items 为准；
 * taxable/socialBase 为 PG boolean 直映 Boolean。
 *
 * <p>实体直映（@TableName/@TableId ASSIGN_ID，照模块脚手架口径）；
 * id 雪花 Long + ToStringSerializer 字符串出参（Long 外键同）；JSON 整块 text 列用 String；
 * date 列 LocalDate、timestamp 列 LocalDateTime、numeric 列 BigDecimal、boolean 列 Boolean。
 */
@Data
@Accessors(chain = true)
@TableName("hr_salary_item")
public class HrSalaryItem implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（雪花 ID，应用层生成，序列化为字符串避免前端精度丢失） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 所属薪资结构 hr_salary_structure.id（契约 structureId） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long structureId;

    /** 薪资项名称 */
    private String name;

    /** 增减项：earning 增项 / deduction 扣项 */
    private String kind;

    /** 是否计税（社保扣款/个税扣款 false） */
    private Boolean taxable;

    /** 是否计入参保基数（仅基本工资 true，参保基数按定薪基本工资钳位） */
    private Boolean socialBase;

    /** 计算公式（引用考勤月报变量与固定系数；空串=固定金额项） */
    private String formula;

    /** 结构行项目默认金额（元；按公式计算项默认 0，实际金额以定薪版本 items 为准） */
    private BigDecimal amount;

    /** 备注 */
    private String remark;

    /** 逻辑删除标志（0 存在 1 删除；显式 UPDATE，不用 @TableLogic） */
    @JsonIgnore
    private String delFlag;

    /** 租户 id */
    @JsonIgnore
    private String tenantId;

    /** 乐观锁版本号：修改必带，仓储显式 WHERE revision 且 SET revision+1（不用 @Version） */
    private Integer revision;

    @JsonIgnore
    private String createBy;

    @JsonIgnore
    private LocalDateTime createTime;

    @JsonIgnore
    private String updateBy;

    @JsonIgnore
    private LocalDateTime updateTime;
}
