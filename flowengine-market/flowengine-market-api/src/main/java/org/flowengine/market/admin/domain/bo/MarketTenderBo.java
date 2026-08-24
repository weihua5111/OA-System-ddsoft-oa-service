package org.flowengine.market.admin.domain.bo;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.page.PageQuery;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 招标 BO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class MarketTenderBo extends PageQuery {

    /** 主键ID */
    private String id;

    /** 标题 */
    @NotBlank(message = "标题不能为空")
    private String title;

    /** 内容 */
    private String content;

    /** 招标类型: 1-招标 2-中标 3-招标公告 */
    @NotBlank(message = "招标类型不能为空")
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

    /** 地区 */
    private String region;

    /** 行业 */
    private String industry;

    /** 状态: 1-报名中 2-已截止 3-已结束 */
    private String status;
}
