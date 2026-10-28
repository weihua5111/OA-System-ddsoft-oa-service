package org.flowengine.crm.application.export;

import java.util.Map;

/**
 * 导出取数端口（模块 → 取数函数的注册表条目）。
 *
 * <p>20261026-chenweihua：全量导出要跨十几个模块，每个模块的数据范围、筛选口径都不一样，
 * 所以取数按模块注册而不是写成一大坨 if-else。
 *
 * <p><b>实现只能走该模块既有的 Repository</b>（零 XML、零裸 SQL、零 @Select），
 * 查询条件映射成该模块的 Query 对象后再查 —— 导出的范围必须与列表页看到的一致。
 */
public interface CrmExportRowProvider {

    /** 模块标识，与前端传的 module 一致（customer / lead / contact …） */
    String module();

    /**
     * 取一批数据。
     *
     * @param query    前端传来的列表筛选条件（原样透传，未识别的键忽略）
     * @param pageNum  第几批，从 1 开始
     * @param pageSize 每批条数
     * @return 本批数据与该模块在当前条件下的总条数
     */
    CrmExportPage fetchPage(Map<String, Object> query, int pageNum, int pageSize);
}
