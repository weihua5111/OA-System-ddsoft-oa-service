package org.flowengine.partner.application.dto;

import lombok.Data;
import lombok.experimental.Accessors;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 客户集中度分组（契约 05 卷 §5.10 GET /partner/analytics/concentration，附录 ConcentrationGroup 逐字）。
 * 20261116-chenweihua：M8.7 按角色口径统计单一伙伴采购额占比（防低价供应商爆雷）。
 * 一个伙伴多角色时计入每个角色组；items 按 share 降序，groups 按 topShare 降序；
 * level 取该组最高集中伙伴的等级（demo concentrationGroups 逐字）。
 */
@Data
@Accessors(chain = true)
public class PartnerConcentrationGroupDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 角色口径：supplier/dealer/agent/isv/service/outsourcer/strategic */
    private String role;

    /** 角色中文名 */
    private String roleLabel;

    /** 该口径下的伙伴数 */
    private Integer partnerCount;

    /** 该口径采购总额（万元） */
    private BigDecimal totalAmount;

    /** 明细：按占比降序 */
    private List<PartnerConcentrationItemDTO> items;

    /** 该口径最高集中伙伴 id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long topPartnerId;

    /** 最高占比 0–1 */
    private BigDecimal topShare;

    /** 该组集中度等级：normal/alert/critical */
    private String level;
}