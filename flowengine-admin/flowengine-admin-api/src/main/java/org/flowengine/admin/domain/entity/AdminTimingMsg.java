package org.flowengine.admin.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 定时消息实体
 * 迁移自jeespring-framework/timingmsg/TimingMsgEntity.java
 */
@Data
@TableName("fe_admin_timing_msg")
public class AdminTimingMsg implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 唯一ID */
    private String uid;

    /** 发送人用户ID */
    private String userId;

    /** 消息内容 */
    private String content;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 发送时间 */
    private LocalDateTime startDate;

    /** 发送状态 */
    private Integer sendFlag;

    /** 重发次数 */
    private Integer resendNum;

    /** 消息类型 */
    private String msgType;

    /** 错误信息 */
    private String errorMsg;

    /** 数据Key */
    private String dataKey;

    /** 备注 */
    private String remark;

    /** 创建者 */
    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 删除标志（0:正常, 1:删除） */
    @TableLogic
    private String delFlag;

    /** 租户编码 */
    private String tenantCode;
}
