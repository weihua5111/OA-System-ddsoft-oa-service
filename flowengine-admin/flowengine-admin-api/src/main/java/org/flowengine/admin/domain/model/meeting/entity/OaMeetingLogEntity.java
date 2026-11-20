package org.flowengine.admin.domain.model.meeting.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 会议操作日志实体 - 对应表 oa_meeting_log
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("oa_meeting_log")
public class OaMeetingLogEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 关联表ID(会议ID/纪要ID等) */
    private String tableId;

    /** 表名 */
    private String tableName;

    /** 操作类型 */
    private String operationType;

    /** 用户ID */
    private Long userId;

    /** 用户名称 */
    private String userName;

    /** 日志内容 */
    private String memo;

    /** IP地址 */
    private String ipAddress;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    // ==================== 常量定义 ====================

    /** 表名常量 */
    public static final String TABLE_MEETING = "oa_meeting";
    public static final String TABLE_MINUTES = "oa_meeting_minutes";

    /** 操作类型常量 */
    public static final String OP_CREATE = "create";
    public static final String OP_UPDATE = "update";
    public static final String OP_DELETE = "delete";
    public static final String OP_SIGN_IN = "sign_in";
    public static final String OP_SIGNUP = "signup";
    public static final String OP_REMIND = "remind";
    public static final String OP_SHARE = "share";
    public static final String OP_CANCEL = "cancel";
}
