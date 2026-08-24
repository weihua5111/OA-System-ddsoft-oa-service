package org.flowengine.admin.domain.model.community.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 微博点赞实体 - 对应表 community_microblog_like
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("community_microblog_like")
public class MicroblogLikeEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 微博ID */
    private Long microblogId;

    /** 用户ID */
    private Long userId;

    /** 用户名称 */
    private String userName;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 删除标志 */
    @TableLogic
    private String delFlag;

    /** 租户编码 */
    private String tenantCode;
}
