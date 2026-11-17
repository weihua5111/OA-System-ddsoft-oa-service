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
import java.time.LocalDateTime;

/**
 * 定薪档案（表 hr_salary_profile，V20261117_08）。
 * 20261117-chenweihua：每人当前薪资结构+当前生效版本（未删除内每人一条，部分唯一索引 WHERE del_flag='0'）；
 * FR-PAY-02 字段级权限仅 hr:payroll:salary:view 可见；currentVersionId 按生效日推导，未来版本不生效。
 *
 * <p>实体直映（@TableName/@TableId ASSIGN_ID，照模块脚手架口径）；
 * id 雪花 Long + ToStringSerializer 字符串出参（Long 外键同）；JSON 整块 text 列用 String；
 * date 列 LocalDate、timestamp 列 LocalDateTime、numeric 列 BigDecimal、boolean 列 Boolean。
 */
@Data
@Accessors(chain = true)
@TableName("hr_salary_profile")
public class HrSalaryProfile implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（雪花 ID，应用层生成，序列化为字符串避免前端精度丢失） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 员工 sys_user.user_id（未删除内每人一条，部分唯一索引） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long userId;

    /** 当前薪资结构 hr_salary_structure.id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long structureId;

    /** 当前生效定薪版本 hr_salary_profile_version.id（契约 currentVersionId；按生效日推导，未来版本不生效） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long currentVersionId;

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
