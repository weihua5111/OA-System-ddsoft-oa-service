package org.flowengine.market.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 百科词条PO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName("market_wiki_entry")
public class MarketWikiEntryPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 词条ID */
    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 词条标题 */
    private String entryTitle;

    /** 词条内容 */
    private String entryContent;

    /** 词条分类ID */
    private String categoryId;

    /** 编辑用户ID */
    private String userId;

    /** 浏览数量 */
    private Integer readCount;

    /** 收藏数量 */
    private Integer favoriteCount;

    /** 点赞数量 */
    private Integer likeCount;

    /** 版本号 */
    private Integer version;

    /** 词条状态 */
    private String status;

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
