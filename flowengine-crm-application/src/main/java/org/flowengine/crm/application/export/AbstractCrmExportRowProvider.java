package org.flowengine.crm.application.export;

import org.flowengine.crm.domain.common.PageResult;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * 导出取数端口的公共实现。
 *
 * <p>20261026-chenweihua：各模块的取数实现只差三件事 ——
 * 模块名、Query 类型、怎么用仓储取一页。筛选条件映射（前端自由对象 → 模块 Query）
 * 与分页结果包装在基类里统一做，各模块实现只写自己那一行仓储调用。
 *
 * @param <Q> 该模块的 Query 类型
 */
public abstract class AbstractCrmExportRowProvider<Q> implements CrmExportRowProvider {

    /** 模块标识 */
    private final String module;

    /** 该模块的 Query 类型 */
    private final Class<Q> queryType;

    protected AbstractCrmExportRowProvider(String module, Class<Q> queryType) {
        this.module = module;
        this.queryType = queryType;
    }

    @Override
    public String module() {
        return module;
    }

    @Override
    public CrmExportPage fetchPage(Map<String, Object> query, int pageNum, int pageSize) {
        Q condition = CrmExportQueryMapper.map(query, queryType);
        PageResult<?> result = loadPage(condition, pageNum, pageSize);
        return CrmExportPage.of(result.getRows(), result.getTotal());
    }

    /**
     * 按模块自身的口径取一批数据。
     *
     * <p>实现里必须走该模块既有的 Repository（零 XML、零裸 SQL、零 @Select），
     * 并沿用该模块列表接口的数据权限口径 —— 导出的范围必须与用户看到的列表一致。
     *
     * @param query    已填好筛选条件的 Query
     * @param pageNum  第几批，从 1 开始
     * @param pageSize 每批条数
     * @return 分页结果（行 + 总条数）
     */
    protected abstract PageResult<?> loadPage(Q query, int pageNum, int pageSize);

    /**
     * 内存分页：全量行 + 批次号 → 该批的行与总数。
     *
     * <p>20261106-chenweihua（审计 B4）：原来两个内存分页的导出（业绩提成、员工绩效）
     * 各写了一遍 {@code (pageNum - 1) * pageSize} —— 这两个都是 int，
     * 前端传 {@code pageNum=30000000&pageSize=100} 时乘积溢出成负数，
     * {@code subList(负数, …)} 直接抛 IndexOutOfBoundsException（HTTP 500）。
     * 溢出路径由请求参数控制，属可稳定触发的异常。
     *
     * <p>现在按 long 计算再夹到 {@code [0, size]}：越界的批次是「这一批没有数据」，
     * 不是「服务端出错」；负数入参同样按第一页处理，与列表接口的
     * {@code normalizePageNum} 口径一致。
     *
     * @param all     全量行（已按模块口径取好）
     * @param pageNum 第几批，从 1 开始
     * @param pageSize 每批条数
     * @param <T>     行类型
     */
    protected static <T> PageResult<T> pageFromList(List<T> all, int pageNum, int pageSize) {
        List<T> rows = all == null ? Collections.emptyList() : all;
        int size = rows.size();
        int safeSize = pageSize <= 0 ? size : pageSize;
        long offset = (long) (Math.max(pageNum, 1) - 1) * safeSize;
        int from = (int) Math.min(Math.max(offset, 0L), size);
        int to = (int) Math.min((long) from + safeSize, size);
        return PageResult.of(rows.subList(from, to), size, pageNum, pageSize);
    }
}
