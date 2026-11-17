package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 联合营销活动新增/修改入参（契约 04 卷通用资源 marketingCampaign / 附录 A.55，owner 档）。
 * 20261116-chenweihua：create 时 usedAmount/leads/conversion 强制 0（契约 §4.5 由后端算，不收前端值）；
 * 通用 update 接受这三个统计字段（运维修正口径，§4.9 注明）。
 * startDate/endDate 为 yyyy-MM-dd 字符串（PO 层 date 列）；owner 为负责人文本（与归属列 ownerId 不同）。
 */
@Data
public class PartnerMarketingCampaignCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    /** 活动名称（必填） */
    private String name;

    /** 伙伴 id（必填） */
    private Long partnerId;

    /** 活动类型：tcma/mdf_coop（必填） */
    private String type;

    /** 预算（万元，缺省 0） */
    private BigDecimal budget;

    /** 已使用金额（万元；create 强制 0，update 可修正） */
    private BigDecimal usedAmount;

    /** 状态：draft/running/settled/closed，缺省 draft */
    private String status;

    /** 开始日期 yyyy-MM-dd（必填） */
    private String startDate;

    /** 结束日期 yyyy-MM-dd（必填） */
    private String endDate;

    /** 线索数（create 强制 0，update 可修正） */
    private Integer leads;

    /** 转化率 0–1（create 强制 0，update 可修正） */
    private BigDecimal conversion;

    /** 负责人文本（缺省空串） */
    private String owner;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：修改必带 */
    private Integer version;
}