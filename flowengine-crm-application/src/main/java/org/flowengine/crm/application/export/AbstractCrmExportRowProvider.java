package org.flowengine.crm.application.export;

import org.flowengine.crm.domain.common.PageResult;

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
}
