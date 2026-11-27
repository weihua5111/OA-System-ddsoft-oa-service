package org.flowengine.wiki.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.Collections;
import java.util.List;

/**
 * 分页结果出参。
 * 20261127-chenweihua：字段名照 answer/okr 已冻结契约（rows/pageNum/pageSize/total），
 * 前端 `@/types/api/wiki` 逐字段消费。
 *
 * <p>放在 domain 模块而非 api 模块：application 与 api 都要引用，
 * 放 api 会让 application 反向依赖 api，依赖方向倒转（照 answer/okr 先例，包名保持 api.vo）。
 *
 * @param <T> 行数据类型
 */
@Data
@Schema(description = "分页结果统一外壳")
public class PageResultVO<T> implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "总记录数")
    private Long total;

    @Schema(description = "当前页数据")
    private List<T> rows;

    @Schema(description = "当前页码，从 1 开始")
    private Integer pageNum;

    @Schema(description = "每页条数")
    private Integer pageSize;

    /** rows 传 null 时归一为空列表：MyBatis-Plus 无记录可能返回 null，透传会让前端整页白屏 */
    public static <T> PageResultVO<T> of(List<T> rows, Long total, Integer pageNum, Integer pageSize) {
        PageResultVO<T> result = new PageResultVO<>();
        result.setRows(rows == null ? Collections.emptyList() : rows);
        result.setTotal(total == null ? 0L : total);
        result.setPageNum(pageNum);
        result.setPageSize(pageSize);
        return result;
    }
}
