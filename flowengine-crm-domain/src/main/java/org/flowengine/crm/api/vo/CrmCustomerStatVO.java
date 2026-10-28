package org.flowengine.crm.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.flowengine.crm.domain.support.CrmNumberSerializer;
import tools.jackson.databind.annotation.JsonSerialize;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 客户数据分析出参。
 * 20261026-chenweihua：dimension 随请求参数变化，所以每一行都要带自己的维度名 ——
 * 前端一次只请求一个维度，但响应里混着多行，返回体必须自描述才能被单独取用。
 *
 * <p>groupName 给的是可直接展示的分组名（枚举维度取契约 §3 的中文名，
 * 自由文本维度取列里的原值），而不是枚举 code：出参里没有第二个 label 字段，
 * 前端拿到的 groupName 就是页面上要显示的那一列文字。
 */
@Data
@Schema(description = "客户数据分析")
public class CrmCustomerStatVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 分组维度：source / status / type / level / industry / city / dept / owner */
    @Schema(description = "分组维度")
    private String dimension;

    /** 分组名称（可直接展示） */
    @Schema(description = "分组名称")
    private String groupName;

    /** 该分组的新增客户数 */
    @Schema(description = "新增客户数")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer newCount;

    /** 该分组新增数占全部新增数的比例（百分数，保留两位小数） */
    @Schema(description = "新增占比（百分数）")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal newRatio;

    /** 该分组客户的跟进次数合计 */
    @Schema(description = "跟进次数")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer followupCount;

    /** 该分组客户的成交金额合计 */
    @Schema(description = "成交金额")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal dealAmount;
}
