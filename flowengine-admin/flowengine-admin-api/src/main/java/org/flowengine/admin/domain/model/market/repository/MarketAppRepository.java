package org.flowengine.admin.domain.model.market.repository;

import org.flowengine.admin.domain.model.market.entity.MarketAppEntity;

import java.util.List;
import java.util.Optional;

/**
 * 应用市场-应用仓储接口
 *
 * @author 陈伟华
 */
public interface MarketAppRepository {

    /**
     * 根据ID查询
     */
    Optional<MarketAppEntity> findById(Long id);

    /**
     * 分页查询
     */
    List<MarketAppEntity> findPage(String appGroup, String boutique, String recommend, String appName, String status, Integer pageNum, Integer pageSize);

    /**
     * 统计数量
     */
    Long count(String appGroup, String boutique, String recommend, String appName, String status);

    /**
     * 查询精品应用
     */
    List<MarketAppEntity> findBoutiqueApps(Integer limit);

    /**
     * 查询推荐应用
     */
    List<MarketAppEntity> findRecommendApps(Integer limit);

    /**
     * 根据分类查询
     */
    List<MarketAppEntity> findByAppGroup(String appGroup);

    /**
     * 关键词搜索
     */
    List<MarketAppEntity> search(String keyword, Integer limit);

    /**
     * 保存应用
     */
    Long save(MarketAppEntity entity);

    /**
     * 更新应用
     */
    boolean update(MarketAppEntity entity);

    /**
     * 删除应用
     */
    boolean deleteById(Long id);

    /**
     * 更新安装次数
     */
    boolean incrementInstallCount(Long id);
}
