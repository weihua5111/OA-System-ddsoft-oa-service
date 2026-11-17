package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 认证快照新增/修改入参（契约 05 卷 §5.1 桥接 certification / 附录 A.43，owner 档）。
 * 20261116-chenweihua：level 为认证等级自由文本；validTo 为 yyyy-MM-dd 文本（可空）；
 * status 仅 active/expiring/expired，缺省 active。
 */
@Data
public class PartnerCertificationCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    /** 伙伴名称（必填） */
    private String partner;

    /** 认证等级（必填，自由文本） */
    private String level;

    /** 有效期 yyyy-MM-dd（可空） */
    private String validTo;

    /** 状态：active/expiring/expired，缺省 active */
    private String status;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：修改必带 */
    private Integer version;
}