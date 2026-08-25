package org.flowengine.service.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.domain.BaseEntity;

import java.io.Serial;
import java.time.LocalDateTime;

/**
 * 工单回复实体
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("service_work_order_reply")
public class WorkOrderReply extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId("id")
    private Long id;

    /** 工单ID */
    private Long orderId;

    /** 回复内容 */
    private String content;

    /** 回复类型 (1-用户回复 2-客服回复) */
    private Integer replyType;

    /** 回复人ID */
    private Long userId;

    /** 回复人名称 */
    private String userName;

    /** 是否内部回复 */
    private Boolean isInternal;

    /** 删除标志 (0-存在 1-删除) */
    private String delFlag;

    public static final int REPLY_TYPE_USER = 1;
    public static final int REPLY_TYPE_SERVICE = 2;
}
