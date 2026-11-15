package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 交付里程碑新增入参（契约 02 卷 §2.3 POST /partner/fulfillment/order/milestone）。
 */
@Data
public class PartnerMilestoneCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long poId;
    /** 里程碑名称（必填） */
    private String name;
    /** 计划完成日期 yyyy-MM-dd（必填） */
    private String planDate;
    /** 负责人姓名（缺省取订单采购员） */
    private String owner;
    /** 状态（缺省 pending） */
    private String status;
}
