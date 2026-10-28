package org.flowengine.crm.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.flowengine.crm.domain.support.CrmNumberSerializer;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 销售排名出参。
 * 20261026-chenweihua：ownerId 是雪花 id，JSON 侧必须是字符串 ——
 * 19 位十进制数超出 JS number 的安全整数范围，按 number 传过去会丢精度。
 *
 * <p>deptName 允许为空：商机表与订单表只冗余了部门 id，没冗余部门名，
 * 部门名要回客户表取，该成员名下没有客户时就是空，此时宁可不填也不编一个部门名。
 */
@Data
@Schema(description = "销售排名")
public class CrmRankVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 排名，从 1 开始 */
    @Schema(description = "排名")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer rank;

    /** 归属人 id（雪花 id，JSON 侧为字符串） */
    @Schema(description = "归属人 id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long ownerId;

    /** 归属人姓名 */
    @Schema(description = "归属人姓名")
    private String ownerName;

    /** 归属部门名称；该成员名下没有客户记录时为空 */
    @Schema(description = "归属部门名称")
    private String deptName;

    /**
     * 业绩金额合计。
     * 默认口径是已通过审批的订单金额合计；排名口径为「新增客户数」时，
     * 这里是客户表上的成交金额快照（total_amount）。
     */
    @Schema(description = "业绩金额")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal amount;

    /**
     * 业绩单据数。
     * 默认口径是订单数；排名口径为「新增客户数」时，这里是新增客户数。
     */
    @Schema(description = "业绩数量")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer count;
}
