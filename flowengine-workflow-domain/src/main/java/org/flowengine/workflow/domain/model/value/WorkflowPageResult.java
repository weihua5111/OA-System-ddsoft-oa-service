package org.flowengine.workflow.domain.model.value;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import java.util.List;

/**
 * Workflow 分页结果值对象
 *
 * <p>统一 Workflow 上下文内的分页响应格式，与外部的 PageResult 解耦，
 * 防止外部格式变化影响 Workflow 内部。
 *
 * @author 陈伟华
 * @since 2026-04-12 阶段二十八
 */
@Data
@Schema(description = "分页结果")
public class WorkflowPageResult<T> {

    @Schema(description = "数据列表")
    private List<T> rows;

    @Schema(description = "总记录数")
    private long total;

    @Schema(description = "当前页码")
    private int pageNum;

    @Schema(description = "每页大小")
    private int pageSize;

    @Schema(description = "总页数")
    private int pages;

    public WorkflowPageResult() {}

    public WorkflowPageResult(List<T> rows, long total, int pageNum, int pageSize) {
        this.rows = rows;
        this.total = total;
        this.pageNum = pageNum;
        this.pageSize = pageSize;
        this.pages = pageSize > 0 ? (int) Math.ceil((double) total / pageSize) : 0;
    }

    public static <T> WorkflowPageResult<T> of(List<T> rows, long total, int pageNum, int pageSize) {
        return new WorkflowPageResult<>(rows, total, pageNum, pageSize);
    }

    public static <T> WorkflowPageResult<T> empty(int pageNum, int pageSize) {
        return new WorkflowPageResult<>(List.of(), 0, pageNum, pageSize);
    }
}
