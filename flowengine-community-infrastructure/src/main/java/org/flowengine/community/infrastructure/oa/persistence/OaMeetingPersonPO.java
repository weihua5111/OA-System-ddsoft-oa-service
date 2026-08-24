package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * OA会议人员PO
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_oa_meeting_person")
@KeySequence("fe_oa_meeting_person_seq")
public class OaMeetingPersonPO extends OaBasePO {

    @TableField("meeting_id")
    private String meetingId;

    @TableField("user_id")
    private String userId;

    @TableField("user_name")
    private String userName;

    @TableField("user_dept")
    private String userDept;

    @TableField("attend_status")
    private String attendStatus;

    @TableField("sign_time")
    private LocalDateTime signTime;

    @TableField("sort")
    private Integer sort;
}
