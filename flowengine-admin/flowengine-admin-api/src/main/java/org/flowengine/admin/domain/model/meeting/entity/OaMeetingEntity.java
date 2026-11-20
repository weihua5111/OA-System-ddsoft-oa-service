package org.flowengine.admin.domain.model.meeting.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 会议主表实体 - 对应表 oa_meeting
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("oa_meeting")
public class OaMeetingEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 会议标题 */
    private String title;

    /** 会议类型 */
    private String type;

    /** 会议状态: not_started-未开始, starting-即将开始, ongoing-进行中, completed-已完成 */
    private String status;

    /** 开始时间 */
    private LocalDateTime beginDate;

    /** 结束时间 */
    private LocalDateTime endDate;

    /** 报名截止时间 */
    private LocalDateTime deadline;

    /** 会议内容 */
    private String content;

    /** 会议室ID */
    private String roomId;

    /** 主持人ID */
    private Long hostUserId;

    /** 记录人ID */
    private Long logUserId;

    /** 发起人ID */
    private Long convenor;

    /** 通知文本 */
    private String noticeText;

    /** 通知类型 */
    private String noticeType;

    /** 提前多少分钟提醒 */
    private Integer noticeBeforeMinutes;

    /** 提醒次数 */
    private Integer noticeTimes;

    /** 提醒间隔(分钟) */
    private Integer noticeTimeInterval;

    /** 参与人数 */
    private Integer userCount;

    /** 通知文本 */
    private String noticeText1;

    /** 通知类型 */
    private String noticeType1;

    /** 创建人 */
    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新人 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 删除标志 */
    @TableLogic
    private String delFlag;

    /** 备注 */
    private String remark;

    // ==================== 常量定义 ====================

    /** 会议状态常量 */
    public static final String STATUS_NOT_STARTED = "not_started";
    public static final String STATUS_STARTING = "starting";
    public static final String STATUS_ONGOING = "ongoing";
    public static final String STATUS_COMPLETED = "completed";
    /** 已取消：持久化状态，不按时间推导 */
    public static final String STATUS_CANCELLED = "cancelled";

    /** 前端状态映射(中文) */
    public static final String STATUS_NOT_STARTED_TEXT = "未开始";
    public static final String STATUS_STARTING_TEXT = "即将开始";
    public static final String STATUS_ONGOING_TEXT = "进行中";
    public static final String STATUS_COMPLETED_TEXT = "已完成";
    public static final String STATUS_CANCELLED_TEXT = "已取消";
}
