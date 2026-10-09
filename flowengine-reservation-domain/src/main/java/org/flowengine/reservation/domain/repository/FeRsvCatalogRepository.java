package org.flowengine.reservation.domain.repository;

import org.flowengine.reservation.domain.common.PageResult;
import org.flowengine.reservation.domain.entity.FeRsvCatalog;

/**
 * 场景配置包仓储。
 * 20261007-chenweihua：领域层只认这个端口，不认 Mapper。
 */
public interface FeRsvCatalogRepository {

    /**
     * 按主键查配置包（只查未删除）。
     *
     * @param id 配置包主键
     * @return 配置包实体，不存在返回 null
     */
    FeRsvCatalog selectById(Long id);

    /**
     * 新增配置包。
     *
     * @param catalog 配置包实体
     * @return 配置包主键
     */
    Long insert(FeRsvCatalog catalog);

    /**
     * 整行更新配置包（调用方负责保留不应被覆盖的列，如 pack/version/applyCount）。
     *
     * @param catalog 配置包实体，必须带 id
     * @return 影响行数
     */
    int update(FeRsvCatalog catalog);

    /**
     * 逻辑删除配置包，带 del_flag='0' 谓词。
     *
     * @param id 配置包主键
     * @return 影响行数
     */
    int deleteById(Long id);

    /**
     * 分页查配置包（仅未删除），供后台管理页。
     *
     * @param pageNum  页码（从 1 开始）
     * @param pageSize 每页条数
     * @param keyword 名称/编码模糊匹配，为空则不限
     * @return 分页结果
     */
    PageResult<FeRsvCatalog> selectPage(int pageNum, int pageSize, String keyword);
}
