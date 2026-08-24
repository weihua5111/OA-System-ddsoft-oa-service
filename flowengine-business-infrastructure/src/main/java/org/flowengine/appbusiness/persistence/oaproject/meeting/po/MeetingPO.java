package org.flowengine.appbusiness.persistence.oaproject.meeting.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 会议PO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@TableName("oa_meeting")
public class MeetingPO {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 会议编号 */
    private String meetingNo;

    /** 会议标题 */
    private String meetingTitle;

    /** 会议类型1-周会 2-月会 3-临时 */
    private Integer meetingType;

    /** 主持人ID */
    private Long hostUserId;

    /** 主持人姓名 */
    private String hostUserName;

    /** 会议状态1-待开 2-进行中 3-已结束 4-已取消 */
    private Integer status;

    /** 开始时间 */
    private LocalDateTime startTime;

    /** 结束时间 */
    private LocalDateTime endTime;

    /** 会议地点 */
    private String location;

    /** 会议室ID */
    private Long meetingRoomId;

    /** 参会人员ID集合 */
    private String attendeeUserIds;

    /** 参会人员姓名 */
    private String attendeeNames;

    /** 会议描述 */
    private String description;

    /** 会议时长(分钟) */
    private Integer duration;

    /** 是否发送通知0-否 1-是 */
    private String sendNotification;

    /** 取消原因 */
    private String cancelReason;

    /** 已读标记0-未读 1-已读 */
    private String readFlag;

    /** 租户ID */
    private Long tenantId;

    /** 删除标记0-正常 1-删除 */
    private String delFlag;

    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}
