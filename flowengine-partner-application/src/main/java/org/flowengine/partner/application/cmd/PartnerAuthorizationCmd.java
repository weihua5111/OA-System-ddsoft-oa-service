package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 经销授权新增/修改入参（契约 03 卷 §3.2，附录 A.100.5）。
 * 20261116-chenweihua：字段以附录 A 为准；version 修改必带。
 * 修改时 partnerId 不可变更，服务层以存量记录的 partnerId 为准；
 * authNo / status / suspendReason / terminateReason 由服务端维护，不收客户端入参。
 */
@Data
public class PartnerAuthorizationCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    /** 所属伙伴 id（新建必带） */
    private Long partnerId;

    /** auth_grade 枚举：exclusive / regional / dealer */
    private String grade;

    /** 授权区域列表（至少一项） */
    private List<String> regions;

    /** 授权产品线列表（至少一项） */
    private List<String> lines;

    /** 生效日，yyyy-MM-dd */
    private String validFrom;

    /** 失效日，yyyy-MM-dd（必须晚于生效日） */
    private String validTo;

    /** 授信额度（万元，必须大于 0） */
    private BigDecimal creditLimit;

    /** 乐观锁版本号：修改必带 */
    private Integer version;
}
