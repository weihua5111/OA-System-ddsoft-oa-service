package org.flowengine.admin.domain.model.community.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 微博转发实体 - 对应表 community_microblog_forward
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("community_microblog_forward")
public class MicroblogForwardEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 原微博ID */
    private Long originalId;

    /** 转发微博ID */
    private Long forwardId;

    /** 用户ID */
    private Long userId;

    /** 用户名称 */
    private String userName;

    /** 转发理由 */
    private String reason;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 删除标志 */
    @TableLogic
    private String delFlag;

    /** 租户编码 */
    private String tenantCode;
}
