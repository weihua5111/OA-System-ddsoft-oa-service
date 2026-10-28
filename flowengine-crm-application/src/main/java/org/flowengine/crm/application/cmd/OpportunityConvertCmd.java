package org.flowengine.crm.application.cmd;

import lombok.Data;

import java.time.LocalDate;

/**
 * 商机转订单命令对象。
 * 20261026-chenweihua：转单时客户、金额、产品、负责人全部从商机带过来，
 * 只有「下单日期 / 交付日期 / 备注」是订单独有的 —— 它们在商机里没有对应概念，
 * 硬塞进商机再转回来会让商机表承担不属于它的语义。
 *
 * <p>整个对象可为空：前端只点一下「转订单」时，不带任何参数也能转。
 */
@Data
public class OpportunityConvertCmd {

    /** 下单日期，留空取当天 */
    private LocalDate orderDate;

    /** 交付日期 */
    private LocalDate deliveryDate;

    /** 订单备注 */
    private String remark;
}
