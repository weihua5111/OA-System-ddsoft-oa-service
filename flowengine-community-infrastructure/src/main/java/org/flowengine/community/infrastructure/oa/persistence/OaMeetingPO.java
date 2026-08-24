package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;
import java.time.LocalDateTime;

/**
 * OA会议PO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("oa_meeting")
@KeySequence("oa_meeting_seq")
public class OaMeetingPO extends OaBasePO {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 会议标题 */
    @TableField("title")
    private String title;

    /** 会议标题别名（供服务层使用） */
    private String meetingTitle;

    /** 会议室ID */
    @TableField("room_id")
    private String roomId;

    /** 会议室ID别名（供服务层使用） */
    private String meetingRoomId;

    /** 会议室名称 */
    @TableField("room_name")
    private String roomName;

    /** 开始时间 */
    @TableField("start_time")
    private LocalDateTime startTime;

    /** 开始时间别名（供服务层使用） */
    private LocalDateTime beginTime;

    /** 结束时间 */
    @TableField("end_time")
    private LocalDateTime endTime;

    /** 会议状态: scheduled/inProgress/completed/cancelled */
    @TableField("status")
    private String status;

    /** 主持人ID */
    @TableField("host_user_id")
    private String hostUserId;

    /** 主持人ID别名（供服务层使用） */
    private String hostId;

    /** 主持人名称 */
    @TableField("host_user_name")
    private String hostUserName;

    /** 主持人名称别名（供服务层使用） */
    private String hostName;

    /** 主持人头像 */
    @TableField("host_user_photo")
    private String hostUserPhoto;

    /** 参与人ID列表(JSON) */
    @TableField("participant_ids")
    private String participantIds;

    /** 参与人名称列表(JSON) */
    @TableField("participant_names")
    private String participantNames;

    /** 会议内容 */
    @TableField("content")
    private String content;
}
