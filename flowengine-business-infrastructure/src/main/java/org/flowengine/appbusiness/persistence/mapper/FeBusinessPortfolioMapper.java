package org.flowengine.appbusiness.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.business.domain.po.FeBusinessPortfolioPO;

/**
 * 业务组合Mapper接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface FeBusinessPortfolioMapper extends BaseMapper<FeBusinessPortfolioPO> {

    /**
     * 分页查询业务组合列表
     */
    IPage<FeBusinessPortfolioPO> selectPortfolioPage(Page<FeBusinessPortfolioPO> page, @Param("dto") FeBusinessPortfolioPO dto);

    /**
     * 根据ID查询业务组合详情
     */
    FeBusinessPortfolioPO selectPortfolioById(@Param("id") Long id);

    /**
     * 根据组合编码查询
     */
    FeBusinessPortfolioPO selectPortfolioByCode(@Param("portfolioCode") String portfolioCode);

    /**
     * 查询专题下的组合数量
     */
    Integer selectPortfolioCountBySpecialId(@Param("specialId") Long specialId);
}
