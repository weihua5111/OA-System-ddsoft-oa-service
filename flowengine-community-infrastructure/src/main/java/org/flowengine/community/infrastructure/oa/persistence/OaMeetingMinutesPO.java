package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.time.LocalDateTime;

/**
 * OA会议纪要PO
 */
@Data
@TableName("fe_oa_meeting_minutes")
public class OaMeetingMinutesPO {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    @TableField("meeting_id")
    private String meetingId;

    @TableField("minutes_title")
    private String minutesTitle;

    @TableField("minutes_content")
    private String minutesContent;

    @TableField("attender_ids")
    private String attenderIds;

    @TableField("attender_names")
    private String attenderNames;

    @TableField("minutes_file")
    private String minutesFile;

    @TableField("status")
    private String status;

    private String delFlag;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
}
