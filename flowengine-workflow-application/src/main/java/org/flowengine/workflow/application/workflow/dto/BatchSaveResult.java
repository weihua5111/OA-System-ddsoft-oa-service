package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 批量保存步骤配置结果。
 * <p>
 * 设计目的：让 Controller 能据实返回 R.ok/R.fail，而不是无脑 R.ok，
 * 进而让前端能基于 {@code saved} 字段判断"数据真存到数据库了"再弹成功提示。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "批量步骤配置保存结果")
public class BatchSaveResult {

    /**
     * 是否真存到数据库。仅当 expected == actual 且 expected > 0 时为 true。
     */
    @Schema(description = "是否真存到数据库")
    private boolean saved;

    /**
     * 期望保存的条数（剔除空 stepId 后）
     */
    @Schema(description = "期望保存条数")
    private int expected;

    /**
     * 实际成功持久化并通过同事务内反查校验的条数
     */
    @Schema(description = "实际成功条数")
    private int actual;

    /**
     * 失败的 stepId 列表，便于前端定位失败项
     */
    @Schema(description = "失败的 stepId 列表")
    private List<String> failedStepIds;
}