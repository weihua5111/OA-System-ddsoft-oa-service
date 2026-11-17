package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * MDF 市场基金申请新增/修改入参（契约 04 卷通用资源 mdf / 附录 A.39，owner 档）。
 * 20261116-chenweihua：status 仅 apply/approved/executed/reimbursed，缺省 apply。
 */
@Data
public class PartnerMdfApplyCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    /** 经销商名称（必填） */
    private String dealer;

    /** 活动名称（必填） */
    private String activity;

    /** 申请金额（万元，缺省 0） */
    private BigDecimal amount;

    /** 状态：apply/approved/executed/reimbursed，缺省 apply */
    private String status;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：修改必带 */
    private Integer version;
}