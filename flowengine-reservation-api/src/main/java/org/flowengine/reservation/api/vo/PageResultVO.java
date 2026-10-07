package org.flowengine.reservation.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.Collections;
import java.util.List;

/**
 * 分页结果出参。
 * 20261007-chenweihua：依据开发手册 §1.6.2 冻结的字段名，
 * 与前端 {@code src/typings/api/reservation.d.ts} 的 {@code Api.Reservation.PageListResult<T>} 逐字段对应。
 *
 * <p><b>为什么本类不直接复用项目里已有的 {@code PageResult} / {@code TableDataInfo}</b>：
 * 那两套的字段名是 {@code list / pageNo / pageSize} 与 {@code rows / code / msg}，
 * 而预约系统在前端契约里已经冻结为 {@code rows / pageNum / pageSize}。
 * 契约先于实现冻结，若此处改用项目既有字段名，A4 前端按契约写好的取值会全部拿到 undefined，
 * 且分页在页面上表现为「数据渲染了但翻页永远停在第一页」——不报错，极难定位。
 * 因此宁可多一个外壳类，也不让已冻结的前端契约为迁就后端既有命名而返工。
 *
 * <p>本类只是数据外壳，<b>不包在 {@code R} 里</b>：axios 包装层（{@code packages/axios}）的 transform
 * 会解包 {@code R.data}，Controller 直接返回本类即可，调用方拿到的仍是本对象，
 * 多包一层反而会让前端拿到 {@code {code,msg,data:{rows}}} 而取不到 rows。
 *
 * @param <T> 行数据类型，一般为各列表项 VO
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
     * 20261007-chenweihua：rows 允许传 null 并在此归一为空列表——
     * MyBatis-Plus 在无匹配记录时可能返回 null，直接透传会让前端 {@code rows.map()} 抛
     * 「无法读取 null 的属性」而整页白屏，列表页空态反而是最常见的场景，必须在这里兜住。
     *
     * @param rows     当前页数据，可为 null
     * @param total    总记录数
     * @param pageNum  当前页码
     * @param pageSize 每页条数
     * @return 装配好的分页外壳
     */
    public static <T> PageResultVO<T> of(List<T> rows, Long total, Integer pageNum, Integer pageSize) {
        PageResultVO<T> result = new PageResultVO<>();
        result.setRows(rows == null ? Collections.emptyList() : rows);
        result.setTotal(total == null ? 0L : total);
        result.setPageNum(pageNum);
        result.setPageSize(pageSize);
        return result;
    }

    /**
     * 空结果。
     * 20261007-chenweihua：给「无权访问」「条件非法」等需要返回分页结构但没有数据的场景使用，
     * 保持出参形状不变，前端不必为此写两套解析分支。
     *
     * @param pageNum  当前页码
     * @param pageSize 每页条数
     * @param <T>      行数据类型
     * @return 总数为 0 的空分页外壳
     */
    public static <T> PageResultVO<T> empty(Integer pageNum, Integer pageSize) {
        return of(Collections.emptyList(), 0L, pageNum, pageSize);
    }
}
