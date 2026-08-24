package org.flowengine.market.admin.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 招标 VO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class MarketTenderVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    private String id;

    /** 标题 */
    private String title;

    /** 内容 */
    private String content;

    /** 招标类型: 1-招标 2-中标 3-招标公告 */
    private String tenderType;

    /** 预算金额 */
    private BigDecimal budgetAmount;

    /** 预算单位 */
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
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
