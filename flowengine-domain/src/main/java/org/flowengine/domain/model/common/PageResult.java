package org.flowengine.domain.model.common;

import java.util.Collections;
import java.util.List;

/**
 * 领域层分页结果（全仓唯一权威）。
 * 仓储接口不能把 MyBatis 的 IPage 泄漏到签名里 ——
 * 一旦泄漏，领域层就得 import MyBatis，领域层要能脱离数据库框架被单测覆盖（契约 00 卷分层纪律）。
 *
 * <p>rows 允许为空但绝不为 null：列表页空态是最常见的场景，
 * 返回 null 会让调用方 rows.size() 直接空指针，表现为整页白屏。
 *
 * <p><b>字段名即对外 JSON 契约</b>：{@code rows/total/pageNum/pageSize} 与若依
 * {@code TableDataInfo} 口径一致，前端按这四个名字取值。改字段名等于改 API，
 * 不要为了「好看」重命名。
 *
 * <p>本类由 answer / crm / hr / okr / partner / reservation 六个域各自的
 * {@code <domain>.domain.common.PageResult} 合并而来——那六份逐字同构，
 * 合并只改 import，序列化形状不变。
 *
 * <p><b>刻意不合并的四份</b>：{@code common-result} 的是 {@code list/pageNo} 口径、
 * {@code dataquery} 多一个 {@code pages} 字段、{@code community} 只有 {@code records/total}，
 * 它们对外形状不同，合并会改 API。
 *
 * @param <T> 行数据类型
 */
public final class PageResult<T> {

    private final List<T> rows;
    private final long total;
    private final int pageNum;
    private final int pageSize;

    private PageResult(List<T> rows, long total, int pageNum, int pageSize) {
        this.rows = rows == null ? Collections.emptyList() : rows;
        this.total = total;
        this.pageNum = pageNum;
        this.pageSize = pageSize;
    }

    public static <T> PageResult<T> of(List<T> rows, long total, int pageNum, int pageSize) {
        return new PageResult<>(rows, total, pageNum, pageSize);
    }

    public static <T> PageResult<T> empty(int pageNum, int pageSize) {
        return new PageResult<>(Collections.emptyList(), 0L, pageNum, pageSize);
    }

    public List<T> getRows() {
        return rows;
    }

    public long getTotal() {
        return total;
    }

    public int getPageNum() {
        return pageNum;
    }

    public int getPageSize() {
        return pageSize;
    }
}