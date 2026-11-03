package org.flowengine.crm.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.flowengine.crm.domain.support.CrmNumberSerializer;
import tools.jackson.databind.annotation.JsonSerialize;

import java.io.Serial;
import java.io.Serializable;
import java.util.Collections;
import java.util.List;

/**
 * 分页结果出参。
 * 20261026-chenweihua：字段名沿用 reservation 域已冻结的 rows/pageNum/pageSize/total，
 * 与前端 src/types/api/crms.ts 的 CrmPageResult 逐字段对应。
 *
 * <p>为什么放 domain 模块而非 api 模块：VO 是前后端契约定义，application 与 api 都要引用；
 * 若放 api 则 application 反向依赖 api，依赖方向倒转。
 *
 * <p>本类只是数据外壳，不包在 R 里：axios 包装层会解包 R.data，Controller 直接返回本类即可。
 *
 * @param <T> 行数据类型
 */
@Data
@Schema(description = "分页结果统一外壳")
public class PageResultVO<T> implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 总记录数。
     *
     * 20261103-chenweihua：必须显式挂 CrmNumberSerializer。
     * 项目全局 Jackson 配置把所有 Number 序列化成字符串（存量模块的历史口径），
     * 于是 total 回来是 "1" 而不是 1 —— 前端 NPagination 的 item-count 是 Number 类型，
     * 控制台每次都报 "Expected Number with value 1, got String"，
     * 而且分页页数是按字符串比大小算的，条数过 10 就会算错。
     * CRM 契约要求金额 / 计数是 JSON number，这里把它摘出来（与 CrmReportVO.total 同一处置）。
     */
    @Schema(description = "总记录数")
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Long total;

    @Schema(description = "当前页数据")
    private List<T> rows;

    @Schema(description = "当前页码，从 1 开始")
    private Integer pageNum;

    @Schema(description = "每页条数")
    private Integer pageSize;

    /**
     * 组装分页结果。
     * 20261026-chenweihua：rows 允许传 null 并在此归一为空列表 ——
     * MyBatis-Plus 无匹配记录时可能返回 null，直接透传会让前端 rows.map() 抛错整页白屏，
     * 而列表页空态反而是最常见的场景，必须在这里兜住。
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
