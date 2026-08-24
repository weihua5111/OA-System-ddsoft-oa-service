package org.flowengine.admin.domain.model.meeting.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 会议参与人部门人员关联实体 - 对应表 oa_meeting_dept_person
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("oa_meeting_dept_person")
public class OaMeetingDeptPersonEntity implements Serializable {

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

    /** 用户ID */
    private Long userId;

    /** 用户名称 */
    private String userName;

    /** 用户头像 */
    private String userAvatar;

    /** 类型: 1-参与, 2-请假 */
    private String type;

    /** 签到标识: 0-未签到, 1-已签到 */
    private Integer signFlag;

    /** 签到时间 */
    private LocalDateTime signDate;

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

    public static final String SIGN_FLAG_NO = "0";
    public static final String SIGN_FLAG_YES = "1";
}
