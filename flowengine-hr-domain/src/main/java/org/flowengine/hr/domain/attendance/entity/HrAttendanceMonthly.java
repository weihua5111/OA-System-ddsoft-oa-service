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
 * 考勤月报（表 hr_attendance_monthly，V20261117_04）。
 * 20261117-chenweihua：每人每月一条（部分唯一索引 WHERE del_flag='0'），锁定后禁改（重算与编辑均拒绝，规则层把关），作为 P2 薪酬输入；
 * month 非保留字保留原名（varchar(7) 'yyyy-MM'）；should_days 当月只算到今日；actual_days=应出勤-旷工-请假小时/8（可含 0.5）。
 *
 * <p>实体直映（@TableName/@TableId ASSIGN_ID，照模块脚手架口径）；
 * id 雪花 Long + ToStringSerializer 字符串出参；JSON 整块 text 列用 String；
 * date 列 LocalDate、timestamp 列 LocalDateTime、numeric 列 BigDecimal、boolean 列 Boolean。
 */
@Data
@Accessors(chain = true)
@TableName("hr_attendance_monthly")
public class HrAttendanceMonthly implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（雪花 ID，应用层生成，序列化为字符串避免前端精度丢失） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 员工 sys_user.user_id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long userId;

    /** 月份 yyyy-MM（契约 month 字段；未删除内每人每月唯一） */
    private String month;

    /** 应出勤天数（当月只算到今日，未来日不计义务） */
    private BigDecimal shouldDays;

    /** 实出勤天数（=应出勤-旷工-请假小时/8，可含 0.5） */
    private BigDecimal actualDays;

    /** 迟到次数 */
    private Integer lateCount;

    /** 早退次数 */
    private Integer earlyCount;

    /** 旷工次数 */
    private Integer absentCount;

    /** 请假小时数 */
    private BigDecimal leaveHours;

    /** 加班小时数 */
    private BigDecimal overtimeHours;

    /** 是否锁定（hr:att:lock 权限锁定/解锁；锁定后重算与编辑均拒绝） */
    private Boolean locked;

    /** 锁定人登录账号 */
    private String lockedBy;

    /** 锁定时刻 */
    private LocalDateTime lockedTime;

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
