package org.flowengine.market.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 图书信息PO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName("market_book")
public class MarketBookPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 图书ID */
    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 图书名称 */
    private String bookName;

    /** 作者 */
    private String author;

    /** 图书封面 */
    private String coverImage;

    /** 简介 */
    private String description;

    /** 分类ID */
    private String categoryId;

    /** 总章节数 */
    private Integer chapterCount;

    /** 阅读数量 */
    private Integer readCount;

    /** 收藏数量 */
    private Integer favoriteCount;

    /** 下载数量 */
    private Integer downloadCount;

    /** 评分 */
    private BigDecimal rating;

    /** 创建用户ID */
    private String createUser;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 删除标记 */
    @TableLogic
    private Integer delFlag;
}
