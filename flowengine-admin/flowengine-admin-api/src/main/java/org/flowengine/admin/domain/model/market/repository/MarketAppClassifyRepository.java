package org.flowengine.admin.domain.model.market.repository;

import org.flowengine.admin.domain.model.market.entity.MarketAppClassifyEntity;

import java.util.List;
import java.util.Optional;

/**
 * 应用市场-应用分类仓储接口
 *
 * @author 陈伟华
 */
public interface MarketAppClassifyRepository {

    /**
     * 根据ID查询
     */
    Optional<MarketAppClassifyEntity> findById(Long id);

    /**
     * 查询所有启用的分类
     */
    List<MarketAppClassifyEntity> findAllEnabled();

    /**
     * 查询所有分类列表
     */
    List<MarketAppClassifyEntity> findAll();

    /**
     * 根据父ID查询子分类
     */
    List<MarketAppClassifyEntity> findByParentId(Long parentId);

    /**
     * 根据编码查询
     */
    MarketAppClassifyEntity findByCode(String code);

    /**
     * 保存分类
     */
    Long save(MarketAppClassifyEntity entity);

    /**
     * 更新分类
     */
    boolean update(MarketAppClassifyEntity entity);

    /**
     * 删除分类
     */
    boolean deleteById(Long id);

    /**
     * 检查是否有子分类
     */
    boolean hasChildren(Long parentId);

    /**
     * 检查编码是否已存在
     */
    boolean existsByCode(String code, Long excludeId);
}
