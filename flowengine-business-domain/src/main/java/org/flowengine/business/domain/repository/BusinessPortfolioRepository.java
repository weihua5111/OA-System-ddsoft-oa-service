package org.flowengine.business.domain.repository;

import org.flowengine.business.domain.po.FeBusinessPortfolioPO;
import org.flowengine.business.domain.po.FeBusinessConfigPO;
import org.flowengine.business.domain.po.FeBusinessSpecialPO;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import java.util.List;

/**
 * 业务组合仓储接口（定义在 Domain 层，委托 Infrastructure 实现）
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface BusinessPortfolioRepository {

    /**
     * 分页查询业务组合列表
     */
    IPage<FeBusinessPortfolioPO> selectPage(Page<FeBusinessPortfolioPO> page, FeBusinessPortfolioPO dto);

    /**
     * 根据ID查询业务组合详情
     */
    FeBusinessPortfolioPO selectById(Long id);

    /**
     * 根据组合编码查询
     */
    FeBusinessPortfolioPO selectByCode(String portfolioCode);

    /**
     * 查询专题下的组合数量
     */
    Integer selectCountBySpecialId(Long specialId);

    /**
     * 根据专题ID列表查询组合
     */
    List<FeBusinessPortfolioPO> selectBySpecialIds(List<Long> specialIds);

    /**
     * 根据专题ID列表查询启用的业务组合
     */
    List<FeBusinessPortfolioPO> selectAllEnabled();

    /**
     * 查询所有启用的配置（用于组合预览）
     * 注意：此方法需要在 Infrastructure 层实现
     */
    List<FeBusinessConfigPO> selectConfigsByEnabled();

    /**
     * 根据专题ID列表查询专题
     * 用于组合详情中关联专题名称
     */
    List<FeBusinessSpecialPO> selectSpecialsByIds(List<Long> ids);

    /**
     * 查询所有配置数量（用于组合统计）
     */
    Integer selectConfigCount();

    /**
     * 根据专题ID查询专题（用于组合详情中关联专题名称）
     */
    FeBusinessSpecialPO selectSpecialById(Long id);

    /**
     * 插入业务组合
     */
    void insert(FeBusinessPortfolioPO po);

    /**
     * 更新业务组合
     */
    void updateById(FeBusinessPortfolioPO po);

    /**
     * 删除业务组合
     */
    void deleteById(Long id);
}
