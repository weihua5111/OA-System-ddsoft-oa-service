package org.flowengine.market.admin.domain.bo;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.page.PageQuery;

import java.math.BigDecimal;

/**
 * 投标 BO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class MarketTenderBidBo extends PageQuery {

    /** 主键ID */
    private String id;

    /** 招标ID */
    @NotBlank(message = "招标ID不能为空")
    private String tenderId;

    /** 公司名称 */
    @NotBlank(message = "公司名称不能为空")
    private String companyName;

    /** 投标金额 */
    private BigDecimal bidAmount;

    /** 投标文件 */
    private String bidFile;

    /** 投标方案 */
    private String proposal;

    /** 审核意见 */
    private String auditOpinion;

    /** 审核状态: 1-待审核 2-已通过 3-已拒绝 */
    private String status;
}
