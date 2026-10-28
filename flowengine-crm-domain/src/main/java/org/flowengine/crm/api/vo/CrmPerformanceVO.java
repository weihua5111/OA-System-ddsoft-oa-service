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
 * 业绩完成度出参。
 * 20261026-chenweihua：ownerId 是雪花 id，JSON 侧必须是字符串 ——
 * 19 位十进制数超出 JS number 的安全整数范围，按 number 传过去会丢精度，
 * 前端拿到的 id 再回传查询就查不到这条目标。
 *
 * <p>完成率是百分数（保留两位小数），分母为 0 时取 0 而不是 null：
 * 前端要直接渲染成「完成率 0%」，null 会渲染成空白，看起来像接口没返回数据。
 */
@Data
@Schema(description = "业绩完成度")
public class CrmPerformanceVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 归属人 id（雪花 id，JSON 侧为字符串） */
    @Schema(description = "归属人 id")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long ownerId;

    /** 归属人姓名 */
    @Schema(description = "归属人姓名")
    private String ownerName;

    /** 目标金额：窗口内该成员的成交金额目标合计 */
    @Schema(description = "目标金额")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal targetAmount;

    /** 完成金额：窗口内该成员已通过审批的订单金额合计 */
    @Schema(description = "完成金额")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal achievedAmount;

    /** 完成率（百分数，保留两位小数） */
    @Schema(description = "完成率（百分数）")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal completionRate;
}
