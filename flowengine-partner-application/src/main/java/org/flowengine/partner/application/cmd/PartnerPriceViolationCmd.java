package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 价格稽查违规新增/修改入参（契约 03 卷通用资源 violation / 附录 A.41）。
 * 20261116-chenweihua：status 缺省 open；penalty 缺省空串；归属缺省取当前登录人。
 */
@Data
public class PartnerPriceViolationCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    /** 经销商名称（必填） */
    private String dealer;

    /** 违规类型（必填，如 窜货/低价倾销） */
    private String type;

    /** 批次（必填） */
    private String batch;

    /** 区域（必填） */
    private String region;

    /** violation_status 枚举：open / appeal / penalized（缺省 open） */
    private String status;

    /** 处罚措施（缺省空串） */
    private String penalty;

    /** 乐观锁版本号：修改必带 */
    private Integer version;
}
