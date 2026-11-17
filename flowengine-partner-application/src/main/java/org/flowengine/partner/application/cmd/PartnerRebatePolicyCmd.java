package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 返利政策新增/修改入参（契约 04 卷通用资源 rebatePolicy / 附录 A.37，company 档）。
 * 20261116-chenweihua：type/tiers/period 均为自由文本（tiers 是档位描述文本，非 JSON）；
 * status 仅 active/draft，缺省 draft。
 */
@Data
public class PartnerRebatePolicyCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    /** 政策名称（必填） */
    private String name;

    /** 政策类型文本（必填） */
    private String type;

    /** 档位描述文本（必填） */
    private String tiers;

    /** 适用期间文本（必填） */
    private String period;

    /** 状态：active/draft，缺省 draft */
    private String status;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：修改必带 */
    private Integer version;
}