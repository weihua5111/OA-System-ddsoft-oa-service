package org.flowengine.crm.application.cmd;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 活动总结命令对象。
 *
 * <p>20261030-chenweihua：原型《活动详情》的「总结信息」是一份独立的结论数据
 * （实际成本 / 实际收入 / 总结描述），与活动编辑表单的两回事：
 * 编辑改的是策划期填写的内容，总结写的是活动结束后的复盘结果。
 * 合成一份 Cmd 会让「保存编辑」顺手把总结覆盖掉。
 */
@Data
public class CampaignSummaryCmd {

    /** 实际成本 */
    private BigDecimal actualCost;

    /** 实际收入 */
    private BigDecimal actualIncome;

    /** 总结描述 */
    private String summary;
}
