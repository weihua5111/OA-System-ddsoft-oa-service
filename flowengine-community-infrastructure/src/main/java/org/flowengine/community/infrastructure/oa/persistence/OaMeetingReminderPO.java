package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * OA会议提醒PO
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_oa_meeting_reminder")
@KeySequence("fe_oa_meeting_reminder_seq")
public class OaMeetingReminderPO extends OaBasePO {

    @TableField("meeting_id")
    private String meetingId;

    @TableField("remind_type")
    private String remindType;

    @TableField("remind_before")
    private Integer remindBefore;

    @TableField("remind_time")
    private LocalDateTime remindTime;

    @TableField("status")
    private String status;
}
