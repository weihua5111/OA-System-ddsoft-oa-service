package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 通用保存结果。
 * <p>
 * 全模块统一约定：凡涉及"数据真存到数据库才返成功"的接口，Controller 返回 {@code R<SaveResult>}，
 * 前端仅在 {@code saved === true} 时弹"保存成功"提示。
 * <p>
 * 既支持单条保存（{@code expected=1, actual=1, failedIds=[]}），
 * 也支持批量保存（多条合并在一个事务里），所有"保存"语义走同一套规约。
 * <p>
 * 关键约束（实现侧必须遵守）：
 * <ul>
 *   <li>Service 方法必须 {@code @Transactional(rollbackFor = Exception.class)}</li>
 *   <li>写库后必须在同一事务内 selectById / selectList 反查关键字段</li>
 *   <li>反查失败抛 {@code IllegalStateException} 触发整体回滚，并由 Controller 映射为 {@code R.fail(msg, result)}</li>
 *   <li>反查成功才构造 {@code saved=true} 返回，前端据此弹成功</li>
 * </ul>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "通用保存结果")
public class SaveResult {

    /**
     * 是否真存到数据库。仅当 expected==actual 且 expected>0 时为 true。
     */
    @Schema(description = "是否真存到数据库")
    private boolean saved;

    /**
     * 期望保存的条数（剔除空 ID/无效输入后）
     */
    @Schema(description = "期望保存条数")
    private int expected;

    /**
     * 实际成功持久化并通过同事务内反查校验的条数
     */
    @Schema(description = "实际成功条数")
    private int actual;

    /**
     * 失败的业务主键列表（stepId / flowId / configId 等），便于前端定位失败项
     */
    @Schema(description = "失败的主键列表")
    private List<String> failedIds;

    /**
     * 辅助字段：单条保存时回填的主键 ID（id / formId / configId 等），
     * 便于 Controller 直接把业务对象带回前端。
     */
    @Schema(description = "回填主键 ID（单条保存时）")
    private String id;

    /**
     * 工厂方法：单条真存成功
     */
    public static SaveResult ok(String id) {
        return new SaveResult(true, 1, 1, List.of(), id);
    }

    /**
     * 工厂方法：单条保存失败
     */
    public static SaveResult fail(String reason) {
        return new SaveResult(false, 1, 0, List.of(reason), null);
    }

    /**
     * 工厂方法：批量保存（全部成功）
     */
    public static SaveResult batchOk(int expected, int actual) {
        return new SaveResult(true, expected, actual, List.of(), null);
    }

    /**
     * 工厂方法：批量保存（部分失败）
     */
    public static SaveResult batchPartial(int expected, int actual, List<String> failedIds) {
        return new SaveResult(actual == expected, expected, actual, failedIds, null);
    }
}