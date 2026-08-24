package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.domain.model.business.entity.MarketMajorApp;

import java.util.List;

/**
 * 市场专业应用 Mapper 接口
 *
 * @author ChenWeihua
 */
@Mapper
public interface MarketMajorAppMapper extends BaseMapper<MarketMajorApp> {

    /**
     * 根据分类ID查询
     */
    List<MarketMajorApp> selectByClassifyId(@Param("classifyId") Long classifyId);

    /**
     * 查询已启用的应用
     */
    List<MarketMajorApp> selectEnabled();

    /**
     * 按类型查询
     */
    List<MarketMajorApp> selectByType(@Param("type") String type);
}
