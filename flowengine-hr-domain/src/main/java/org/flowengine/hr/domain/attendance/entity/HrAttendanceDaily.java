package org.flowengine.hr.domain.attendance.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import lombok.experimental.Accessors;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 考勤日汇总（表 hr_attendance_daily，V20261117_04）。
 * 20261117-chenweihua：每人每日一条，由打卡+排班+单据重算；契约 date 字段映射 work_date 列（date 为 SQL 类型名）；
 * status 是日状态（非单据审批态，保留原列名）。
 *
 * <p>实体直映（@TableName/@TableId ASSIGN_ID，照模块脚手架口径）；
 * id 雪花 Long + ToStringSerializer 字符串出参；JSON 整块 text 列用 String；
 * date 列 LocalDate、timestamp 列 LocalDateTime、numeric 列 BigDecimal、boolean 列 Boolean。
 */
@Data
@Accessors(chain = true)
@TableName("hr_attendance_daily")
public class HrAttendanceDaily implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（雪花 ID，应用层生成，序列化为字符串避免前端精度丢失） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 员工 sys_user.user_id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long userId;

    /** 考勤日期 yyyy-MM-dd（契约 date 字段映射此列，date 为 SQL 类型名） */
    // 20261117-chenweihua B4-T4：@JsonProperty("date") 对齐 attendance.ts HrAttendanceDaily.date 契约键（保留字改名出参别名）。
    @JsonProperty("date")
    private LocalDate workDate;

    /** 当日班次 hr_shift.id（排班成员取排班表，其余默认班次） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long shiftId;

    /** 日状态：normal 正常 / late 迟到 / early 早退 / absent 旷工 / missing 缺卡 / leave 请假 / rest 休息 */
    private String status;

    /** 实际工时（小时） */
    private BigDecimal workHours;

    /** 迟到分钟数 */
    private Integer lateMinutes;

    /** 早退分钟数 */
    private Integer earlyMinutes;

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
