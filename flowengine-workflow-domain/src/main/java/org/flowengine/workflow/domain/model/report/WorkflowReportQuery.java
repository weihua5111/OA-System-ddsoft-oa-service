package org.flowengine.workflow.domain.model.report;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 审批业务报表查询条件（报表端口参数对象）。
 *
 * <p>：新增「业务报表」聚合查询时引入。所有报表 SQL 共用同一份
 * 筛选口径，条件集中在本对象里，避免每个 select 各写一套 &lt;if&gt; 导致口径分叉。</p>
 *
 * <p>AD-002 第七批（WorkflowReportApplicationService 注入端口化）：自
 * infrastructure.workflow.mapper 包原样迁入 domain（字段、fingerprint() 逐字不变），
 * 作为 {@code WorkflowReportRepository} 端口的参数对象直达 MyBatis 参数对象，
 * 不做第二份拷贝映射，避免字段漂移。Mapper XML 按 {@code q.*} 属性访问，无全限定名引用。</p>
 *
 * <p><b>时间区间语义：左闭右开</b> {@code [start, end)}。前端传「结束日期」时由
 * 应用层把它 +1 天再传给本对象，因此 SQL 里不需要再做日期截断，边界不会重复计数。</p>
 *
 * <p><b>数据权限</b>：{@code starter} 与 {@code deptIds} 由应用层根据 scope 计算后填入，
 * SQL 只负责按值过滤。前端传的 scope 不会被直接拼进 SQL，避免越权。</p>
 */
@Data
public class WorkflowReportQuery {

    /** 发起时间下界（含） */
    private LocalDateTime start;

    /** 发起时间上界（不含） */
    private LocalDateTime end;

    /** 流程 key 白名单；为空表示不限流程 */
    private List<String> procKeys;

    /** 流程分类 ID（fe_wf_process_definition.category_id，varchar）；为空表示不限分类 */
    private String categoryId;

    /** 发起人部门 ID 集合（已由应用层展开为子树）；为空表示不限部门 */
    private List<Long> deptIds;

    /** 指定发起人（scope=self 时由应用层填入当前用户 ID）；为空表示不限发起人 */
    private String starter;

    /** 趋势粒度：day / week / month，仅 /trend 使用 */
    private String granularity;

    /** 分组查询返回条数上限（by-category / by-dept） */
    private Integer limit;

    /** 明细分页偏移量 */
    private Integer offset;

    /** 明细分页大小 */
    private Integer size;

    /** 明细排序字段：startTime / durationHours（服务端白名单，不直接拼 SQL） */
    private String sortField;

    /** 明细排序方向：asc / desc */
    private String sortOrder;

    /**
     * 生成缓存指纹：只包含真正影响 SQL 结果的字段。
     *
     * <p>用途：报表聚合结果做 60 秒短缓存，key 必须能区分不同筛选组合；
     * 不含 offset/size（分页明细不缓存）。</p>
     */
    public String fingerprint() {
        return String.valueOf(start) + '|' + end + '|' + (procKeys == null ? "" : String.join(",", procKeys))
                + '|' + (categoryId == null ? "" : categoryId)
                + '|' + (deptIds == null ? "" : deptIds.toString())
                + '|' + (starter == null ? "" : starter)
                + '|' + (granularity == null ? "" : granularity)
                + '|' + (limit == null ? "" : limit);
    }
}
