package org.flowengine.dataquery.domain.ports;

import org.flowengine.dataquery.domain.entity.DataQuerySource;

/**
 * 查询系统原表格文件仓储端口（实现见 infrastructure）。
 *
 * <p>20261117-chenweihua：领域层只关心「按 queryId 存/取/删原文件」，
 * bytea 映射、租户条件、物理删除等持久化细节留在 infrastructure。
 */
public interface DataQuerySourceRepository {

    /** 覆盖保存：同一 queryId 只保留最新一份 */
    void save(DataQuerySource source);

    /** 按查询系统 id 取原文件（含文件内容；不存在返回 null） */
    DataQuerySource selectByQueryId(Long queryId);

    /** 只判断是否留存了原文件，不加载文件内容 */
    boolean exists(Long queryId);

    int deleteByQueryId(Long queryId);
}
