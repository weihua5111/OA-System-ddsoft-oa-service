package org.flowengine.crm.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.flowengine.crm.domain.support.CrmNumberSerializer;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 导入入库结果（BP-06）。
 *
 * <p>20261102-chenweihua：这是向导第 3 步「导入数据」点完之后的返回，
 * 也是第 4 步「导入记录」的数据源。
 *
 * <p><b>三个计数口径</b>（分清它们是这一段的核心）：
 * <ul>
 *   <li>{@code totalCount} —— 文件里有几行数据；</li>
 *   <li>{@code successCount} —— 真正写进库几行；</li>
 *   <li>{@code failCount} —— 没写进去几行。</li>
 * </ul>
 * successCount + failCount = totalCount（**每行都有明确归宿**，
 * 不允许出现「少了几行但没人知道去哪了」）。
 *
 * <p><b>successCount 可能小于预览时的 normalCount</b> ——
 * 预览只做**格式与必填**校验，入库时还会遇到唯一键冲突、外键不存在。
 * 前端文案要说清这一点，不能让用户以为「预览说 98 条正常，怎么只导进去 95 条」。
 */
@Data
@Schema(description = "导入入库结果")
public class CrmImportCommitVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 导入记录 id */
    @JsonSerialize(using = ToStringSerializer.class)
    @Schema(description = "导入记录 id")
    private Long importId;

    /** 文件总行数 */
    @JsonSerialize(using = CrmNumberSerializer.class)
    @Schema(description = "文件总行数")
    private Integer totalCount;

    /** 成功入库条数 */
    @JsonSerialize(using = CrmNumberSerializer.class)
    @Schema(description = "成功入库条数")
    private Integer successCount;

    /** 失败条数 */
    @JsonSerialize(using = CrmNumberSerializer.class)
    @Schema(description = "失败条数")
    private Integer failCount;

    /** 入库失败的逐行原因 [{row, field, message}] */
    @Schema(description = "入库失败原因（按行号）")
    private List<CrmImportErrorVO> errors;

    /** 处理状态：processing / success / failed */
    @Schema(description = "处理状态")
    private String status;
}
