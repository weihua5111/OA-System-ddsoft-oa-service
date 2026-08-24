package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * OA会议部门PO
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_oa_meeting_dept")
@KeySequence("fe_oa_meeting_dept_seq")
public class OaMeetingDeptPO extends OaBasePO {

    @TableField("meeting_id")
    private String meetingId;

    @TableField("dept_id")
    private String deptId;

    @TableField("dept_name")
    private String deptName;
}
