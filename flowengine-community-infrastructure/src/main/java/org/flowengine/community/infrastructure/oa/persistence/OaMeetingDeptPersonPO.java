package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * OA会议部门人员PO
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_oa_meeting_dept_person")
@KeySequence("fe_oa_meeting_dept_person_seq")
public class OaMeetingDeptPersonPO extends OaBasePO {

    @TableField("meeting_id")
    private String meetingId;

    @TableField("dept_id")
    private String deptId;

    @TableField("user_id")
    private String userId;

    @TableField("user_name")
    private String userName;
}
