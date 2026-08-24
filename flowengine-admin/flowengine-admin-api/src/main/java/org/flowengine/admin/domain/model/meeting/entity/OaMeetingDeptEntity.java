package org.flowengine.admin.domain.model.meeting.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 会议参与部门实体 - 对应表 oa_meeting_dept
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("oa_meeting_dept")
public class OaMeetingDeptEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 会议ID */
    private String meetingId;

    /** 部门ID */
    private Long deptId;

    /** 部门名称 */
    private String deptName;

    /** 类型: 1-参与, 2-请假 */
    private String type;

    /** 报名人数 */
    private Integer joinCount;

    /** 请假人数 */
    private Integer leaveCount;

    /** 是否已读: 0-未读, 1-已读 */
    private Integer readFlag;

    /** 备注 */
    private String memo;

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

    // ==================== 常量定义 ====================

    public static final String TYPE_PARTICIPATE = "1";
    public static final String TYPE_LEAVE = "2";

    public static final String READ_FLAG_NO = "0";
    public static final String READ_FLAG_YES = "1";
}
