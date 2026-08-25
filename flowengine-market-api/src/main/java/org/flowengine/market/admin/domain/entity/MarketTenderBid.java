package org.flowengine.market.admin.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 投标记录实体
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName("market_tender_bid")
public class MarketTenderBid implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 招标ID */
    private String tenderId;

    /** 用户ID */
    private Long userId;

    /** 用户名称 */
    private String userName;

    /** 公司名称 */
    private String companyName;

    /** 投标金额 */
    private BigDecimal bidAmount;

    /** 投标文件 */
    private String bidFile;

    /** 投标方案 */
    private String proposal;

    /** 状态: 1-待审核 2-已通过 3-已拒绝 */
    private String status;

    /** 报名时间 */
    private LocalDateTime applyTime;

    /** 审核时间 */
    private LocalDateTime auditTime;

    /** 审核意见 */
    private String auditOpinion;

    /** 审核人 */
    private String auditBy;

    /** 创建者 */
    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新者 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 删除标志: 0-正常 1-删除 */
    @TableLogic
    private Integer delFlag;
}
