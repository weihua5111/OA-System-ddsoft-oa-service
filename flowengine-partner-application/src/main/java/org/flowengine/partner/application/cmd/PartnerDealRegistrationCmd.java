package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 商机报备快照新增/修改入参（契约 05 卷 §5.1 桥接 dealReg / 附录 A.44，owner 档）。
 * 20261116-chenweihua：amount 缺省 0（万元）；expectedDate/protectUntil 为 yyyy-MM-dd 文本（可空）；
 * status 仅 protected/expired/conflict/won，缺省 protected。
 */
@Data
public class PartnerDealRegistrationCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    /** 伙伴名称（必填） */
    private String partner;

    /** 客户名称（必填） */
    private String customer;

    /** 项目名称（必填） */
    private String project;

    /** 预计金额（万元，缺省 0） */
    private BigDecimal amount;

    /** 预计成交日期 yyyy-MM-dd（可空） */
    private String expectedDate;

    /** 保护期截止 yyyy-MM-dd（可空） */
    private String protectUntil;

    /** 状态：protected/expired/conflict/won，缺省 protected */
    private String status;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：修改必带 */
    private Integer version;
}