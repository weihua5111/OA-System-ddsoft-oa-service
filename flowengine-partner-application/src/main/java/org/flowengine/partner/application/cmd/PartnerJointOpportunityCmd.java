package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 联合商机快照新增/修改入参（契约 05 卷 §5.1 桥接 jointOpp / 附录 A.48，owner 档）。
 * 20261116-chenweihua：owner 为业务负责人文本（缺省空串）；crmOpp 缺省空串；
 * amount 缺省 0（万元）；stage 仅 lead/proposal/negotiation/won/lost，缺省 lead。
 */
@Data
public class PartnerJointOpportunityCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    /** 伙伴名称（必填） */
    private String partner;

    /** 联合商机名称（必填） */
    private String name;

    /** 阶段：lead/proposal/negotiation/won/lost，缺省 lead */
    private String stage;

    /** 预计金额（万元，缺省 0） */
    private BigDecimal amount;

    /** 业务负责人姓名文本（缺省空串） */
    private String owner;

    /** CRM 商机号文本（缺省空串） */
    private String crmOpp;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：修改必带 */
    private Integer version;
}