package org.flowengine.admin.infrastructure.market.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.domain.model.market.entity.MarketAppEntity;

/**
 * 应用市场-应用Mapper接口
 *
 * @author 陈伟华
 */
@Mapper
public interface MarketAppMapper extends BaseMapper<MarketAppEntity> {

    /**
     * 根据分组查询应用列表
     */
    java.util.List<MarketAppEntity> selectByAppGroup(@Param("appGroup") String appGroup);

    /**
     * 关键词搜索
     */
    java.util.List<MarketAppEntity> searchByKeyword(@Param("keyword") String keyword, @Param("limit") Integer limit);
}
