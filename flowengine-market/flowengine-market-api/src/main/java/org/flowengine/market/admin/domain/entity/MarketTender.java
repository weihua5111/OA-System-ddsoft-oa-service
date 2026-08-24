package org.flowengine.market.admin.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 招投标实体
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName("market_tender")
public class MarketTender implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 标题 */
    private String title;

    /** 内容 */
    private String content;

    /** 招标类型: 1-招标 2-中标 3-招标公告 */
    private String tenderType;

    /** 预算金额 */
    private BigDecimal budgetAmount;

    /** 预算单位: 万元/元 */
    private String budgetUnit;

    /** 联系人 */
    private String contactName;

    /** 联系电话 */
    private String contactPhone;

    /** 联系邮箱 */
    private String contactEmail;

    /** 开始时间 */
    private LocalDateTime startTime;

    /** 结束时间 */
    private LocalDateTime endTime;

    /** 发布时间 */
    private LocalDateTime publishTime;

    /** 地区 */
    private String region;

    /** 行业 */
    private String industry;

    /** 状态: 1-报名中 2-已截止 3-已结束 */
    private String status;

    /** 阅读数 */
    private Integer views;

    /** 报名数 */
    private Integer applyCount;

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
