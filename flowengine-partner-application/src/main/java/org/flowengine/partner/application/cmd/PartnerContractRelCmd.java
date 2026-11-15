package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 伙伴合同/客户关联新增/修改入参（契约 01 卷资源 contractRel，附录 A.9）。
 * 20261115-chenweihua：字段以附录 A 为准；version 修改必带。remark 不在对外形状，不收。
 * 修改时 partnerId 不可变更，服务层以存量记录的 partnerId 为准。
 */
@Data
public class PartnerContractRelCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    /** 所属伙伴 id（新建必带） */
    private Long partnerId;

    private String contractNo;

    private String contractName;

    /** 关联类型：contract 合同 / customer 客户关联 */
    private String contractType;

    /** 合同金额，单位万元 */
    private BigDecimal amount;

    /** 签署日期 yyyy-MM-dd */
    private String signDate;

    /** 到期日期 yyyy-MM-dd */
    private String expireDate;

    /** 中文枚举：履行中 / 已到期 / 待签署 */
    private String status;

    /** 乐观锁版本号：修改必带 */
    private Integer version;
}
