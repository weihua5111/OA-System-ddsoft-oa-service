package org.flowengine.market.admin.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 投标 VO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class MarketTenderBidVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    private String id;

    /** 招标ID */
    private String tenderId;

    /** 招标标题 */
    private String tenderTitle;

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
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
