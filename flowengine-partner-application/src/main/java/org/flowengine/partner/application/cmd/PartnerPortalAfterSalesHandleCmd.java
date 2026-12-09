package org.flowengine.partner.application.cmd;

import lombok.Data;

/**
 * 门户售后平台处理入参（POST /partner/portal/afterSales/{id}/handle）。
 * status 只收 approved / rejected / done（撤销走门户侧 cancel，不由平台处理）；
 * reply 必填，处理结论要可追溯。
 */
@Data
public class PartnerPortalAfterSalesHandleCmd {

    /** 处理结果：approved 已受理 / rejected 已驳回 / done 已完结 */
    private String status;

    /** 处理回复（必填） */
    private String reply;
}
