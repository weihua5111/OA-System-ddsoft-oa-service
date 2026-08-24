package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.time.LocalDateTime;

/**
 * OA会议签到PO
 */
@Data
@TableName("fe_oa_meeting_signin")
public class OaMeetingSigninPO {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    @TableField("meeting_id")
    private String meetingId;

    @TableField("user_id")
    private String userId;

    @TableField("user_name")
    private String userName;

    @TableField("user_dept")
    private String userDept;

    @TableField("sign_in_time")
    private LocalDateTime signInTime;

    @TableField("sign_in_type")
    private String signInType;

    private String delFlag;
}
