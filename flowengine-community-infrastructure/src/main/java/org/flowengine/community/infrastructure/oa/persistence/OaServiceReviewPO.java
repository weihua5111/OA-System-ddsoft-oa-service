package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * OA服务评价PO
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_oa_service_review")
@KeySequence("fe_oa_service_review_seq")
public class OaServiceReviewPO extends OaBasePO {

    @TableField("service_id")
    private String serviceId;

    @TableField("user_id")
    private String userId;

    @TableField("user_name")
    private String userName;

    @TableField("rating")
    private Integer rating;

    @TableField("comment")
    private String comment;

    @TableField("reply")
    private String reply;

    @TableField("reply_time")
    private LocalDateTime replyTime;
}
