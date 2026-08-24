package org.flowengine.infrastructure.im.po;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * ImReplyRating PO - Reply Rating Persistence Object
 *
 * @author ChenWeihua
 * @date 2026-05-10
 */
@Data
@TableName("im_reply_rating")
public class ImReplyRatingPO {

    @TableId(type = IdType.INPUT)
    private String ratingId;

    private Long userId;

    private String targetType;

    private String targetId;

    private Integer ratingType;

    private String ratingContent;

    /** Rating tags: accurate, fast, helpful */
    private String ratingTags;

    /** Rating score (0-5 points) */
    private BigDecimal ratingScore;

    @TableField(select = false)
    private String createBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(select = false)
    private String updateBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    private Integer delFlag;
}
