package org.flowengine.hr.domain.attendance.entity;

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
 * 假期余额（表 hr_leave_balance，V20261117_04）。
 * 20261117-chenweihua：员工×假期类型×年度唯一（部分唯一索引 WHERE del_flag='0'）；
 * 单位统一「天」（调休 8 小时折算 1 天，半天 0.5）；余额=quota-used-frozen；frozen 审批中冻结，驳回/取消解冻，生效转 used。
 *
 * <p>实体直映（@TableName/@TableId ASSIGN_ID，照模块脚手架口径）；
 * id 雪花 Long + ToStringSerializer 字符串出参；JSON 整块 text 列用 String；
 * date 列 LocalDate、timestamp 列 LocalDateTime、numeric 列 BigDecimal、boolean 列 Boolean。
 */
@Data
@Accessors(chain = true)
@TableName("hr_leave_balance")
public class HrLeaveBalance implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（雪花 ID，应用层生成，序列化为字符串避免前端精度丢失） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 员工 sys_user.user_id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long userId;

    /** 假期类型 hr_leave_type.id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long leaveTypeId;

    /** 额度年度 */
    private Integer year;

    /** 年度额度（天；年假法定阶梯 0/5/10/15，调休半天粒度 0.5） */
    private BigDecimal quota;

    /** 已使用（天） */
    private BigDecimal used;

    /** 审批中冻结（天；单据驳回/取消解冻，生效转 used） */
    private BigDecimal frozen;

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
