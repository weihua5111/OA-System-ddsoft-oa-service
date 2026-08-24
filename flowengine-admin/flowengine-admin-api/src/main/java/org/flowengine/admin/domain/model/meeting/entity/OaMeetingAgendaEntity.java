package org.flowengine.admin.domain.model.meeting.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 会议议程实体 - 对应表 oa_meeting_agenda
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("oa_meeting_agenda")
public class OaMeetingAgendaEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 会议ID */
    private String meetingId;

    /** 排序号 */
    private Integer sort;

    /** 议程标题 */
    private String title;

    /** 议程内容 */
    private String content;

    /** 汇报部门ID */
    private Long reportDeptId;

    /** 汇报部门名称 */
    private String reportDeptName;

    /** 汇报人ID */
    private Long reportUserId;

    /** 汇报人名称 */
    private String reportUserName;

    /** 汇报人头像 */
    private String reportUserAvatar;

    /** 议题结论 */
    private String conclusion;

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
}
