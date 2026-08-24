package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.domain.model.business.entity.MarketQuicklyApp;

import java.util.List;

/**
 * 市场快捷应用 Mapper 接口
 *
 * @author ChenWeihua
 */
@Mapper
public interface MarketQuicklyAppMapper extends BaseMapper<MarketQuicklyApp> {

    /**
     * 根据分类ID查询
     */
    List<MarketQuicklyApp> selectByClassifyId(@Param("classifyId") Long classifyId);

    /**
     * 查询已启用的应用
     */
    List<MarketQuicklyApp> selectEnabled();

    /**
     * 按搜索用查询
     */
    List<MarketQuicklyApp> selectBySearchFor(@Param("searchFor") Integer searchFor);
}
