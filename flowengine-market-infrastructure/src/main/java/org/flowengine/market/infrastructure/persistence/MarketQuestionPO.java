package org.flowengine.market.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 问答问题 PO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName("market_question")
public class MarketQuestionPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    private String title;

    private String content;

    private String authorId;

    private String authorName;

    private String categoryId;

    private String tags;

    private Integer viewCount;

    private Integer answerCount;

    private Integer likeCount;

    private Integer status;

    private Integer isTop;

    private Integer isResolved;

    private String acceptedAnswerId;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
