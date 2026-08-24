package org.flowengine.service.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 工单回复视图对象
 */
@Data
public class WorkOrderReplyVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 回复ID */
    private Long id;

    /** 工单ID */
    private Long orderId;

    /** 回复内容 */
    private String content;

    /** 回复类型 */
    private Integer replyType;

    /** 回复类型名称 */
    private String replyTypeName;

    /** 回复人ID */
    private Long userId;

    /** 回复人名称 */
    private String userName;

    /** 是否内部回复 */
    private Boolean isInternal;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;
}
