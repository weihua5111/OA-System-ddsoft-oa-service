package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * OA会议分享PO
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_oa_meeting_share")
@KeySequence("fe_oa_meeting_share_seq")
public class OaMeetingSharePO extends OaBasePO {

    @TableField("meeting_id")
    private String meetingId;

    @TableField("share_type")
    private String shareType;

    @TableField("share_user_id")
    private String shareUserId;

    @TableField("share_user_name")
    private String shareUserName;

    @TableField("share_time")
    private LocalDateTime shareTime;
}
