package org.flowengine.answer.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.Collections;
import java.util.List;

/**
 * 分页结果出参。
 * 20261126-chenweihua：复制 okr 域已冻结的字段名（rows/pageNum/pageSize/total），
 * 与前端问答页面取值逐字段对应。
 *
 * <p><b>为什么放 domain 模块而非 api 模块</b>：VO 是前后端契约定义，application 与 api
 * 都要引用；若放 api 则 application 反向依赖 api，依赖方向倒转。包名仍保持
 * {@code org.flowengine.answer.api.vo} 不变，契约里的包路径照旧成立（照 OKR 先例）。
 *
 * <p>响应契约（20261126-chenweihua Task 10 修正 T2 遗留口径）：Controller 返回
 * {@code R<PageResultVO<T>>}（照 ObjectiveController 真实形态），前端 request 层解包
 * {@code R.data} 后拿到本类（{total,rows,pageNum,pageSize}）。本类只是分页数据外壳，不承载 code/msg。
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

    /**
     * 组装分页结果。
     * 20261126-chenweihua：rows 允许传 null 并在此归一为空列表——
     * MyBatis-Plus 无匹配记录时可能返回 null，直接透传会让前端 {@code rows.map()} 抛错整页白屏，
     * 而列表页空态反而是最常见的场景，必须在这里兜住（照 okr 先例）。
     */
    public static <T> PageResultVO<T> of(List<T> rows, Long total, Integer pageNum, Integer pageSize) {
        PageResultVO<T> result = new PageResultVO<>();
        result.setRows(rows == null ? Collections.emptyList() : rows);
        result.setTotal(total == null ? 0L : total);
        result.setPageNum(pageNum);
        result.setPageSize(pageSize);
        return result;
    }

    /** 空结果：给「无权访问」等需要返回分页结构但无数据的场景，保持出参形状不变 */
    public static <T> PageResultVO<T> empty(Integer pageNum, Integer pageSize) {
        return of(Collections.emptyList(), 0L, pageNum, pageSize);
    }
}
