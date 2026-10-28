package org.flowengine.crm.application.cmd;

import lombok.Data;

import java.io.Serializable;

/**
 * 客户移入公海入参（契约 §4.1 POST /crm/customer/{id}/to-public）。
 * 20261026-chenweihua：客户表没有「移交原因」列，原因只落日志；
 * 要做成可查询的移交记录需要另建流转流水表，不在本轮范围内。
 */
@Data
public class CustomerToPublicCmd implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 移入公海的原因 */
    private String reason;
}
