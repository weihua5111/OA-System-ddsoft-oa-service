package org.flowengine.market.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 分类信息PO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName("market_category")
public class MarketCategoryPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 分类ID */
    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 分类名称 */
    private String name;

    /** 所属模块：tender-招标/course-课程/book-图书/question-问答/wiki-百科/forum-论坛 */
    private String module;

    /** 父级分类ID */
    private String parentId;

    /** 排序号 */
    private Integer sortOrder;

    /** 内容数量 */
    private Integer orderCount;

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
