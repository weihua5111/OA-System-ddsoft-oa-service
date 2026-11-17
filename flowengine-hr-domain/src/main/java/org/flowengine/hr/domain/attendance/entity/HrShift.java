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
import java.time.LocalDateTime;

/**
 * 考勤班次（表 hr_shift，V20261117_04）。
 * 20261117-chenweihua：上下班/休息时刻是 'HH:mm' 无秒字符串，varchar(8) 原样存取（不用 time 类型，PG time 出参带秒破坏契约）；
 * late_threshold 是迟到判定边界（TC-ATT-02：30 阈值下 29 不算迟到 / 31 算）。
 *
 * <p>实体直映（@TableName/@TableId ASSIGN_ID，照模块脚手架口径）；
 * id 雪花 Long + ToStringSerializer 字符串出参；JSON 整块 text 列用 String；
 * date 列 LocalDate、timestamp 列 LocalDateTime、numeric 列 BigDecimal、boolean 列 Boolean。
 */
@Data
@Accessors(chain = true)
@TableName("hr_shift")
public class HrShift implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（雪花 ID，应用层生成，序列化为字符串避免前端精度丢失） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 班次名称（标准班/早班/晚班等） */
    private String name;

    /** 上班时间 HH:mm（契约 workStart，无秒字符串原样存取） */
    private String workStart;

    /** 下班时间 HH:mm（契约 workEnd） */
    private String workEnd;

    /** 弹性分钟数（标准班 30，早晚班 0） */
    private Integer flexMinutes;

    /** 休息开始 HH:mm（契约 breakStart） */
    private String breakStart;

    /** 休息结束 HH:mm（契约 breakEnd） */
    private String breakEnd;

    /** 迟到判定阈值分钟 */
    private Integer lateThreshold;

    /** 早退判定阈值分钟 */
    private Integer earlyThreshold;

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
