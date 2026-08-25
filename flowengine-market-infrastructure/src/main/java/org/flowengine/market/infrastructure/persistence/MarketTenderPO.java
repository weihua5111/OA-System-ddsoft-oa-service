package org.flowengine.market.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 招标信息PO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName("market_tender")
public class MarketTenderPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 招标ID */
    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 招标标题 */
    private String tenderTitle;

    /** 招标内容 */
    private String tenderContent;

    /** 招标类型 */
    private String tenderType;

    /** 地区 */
    private String region;

    /** 行业分类 */
    private String industry;

    /** 预算金额 */
    private BigDecimal budgetAmount;

    /** 发布时间 */
    private LocalDateTime publishTime;

    /** 截止时间 */
    private LocalDateTime deadline;

    /** 招标状态 */
    private String status;

    /** 阅读数量 */
    private Integer readCount;

    /** 收藏数量 */
    private Integer favoriteCount;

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
