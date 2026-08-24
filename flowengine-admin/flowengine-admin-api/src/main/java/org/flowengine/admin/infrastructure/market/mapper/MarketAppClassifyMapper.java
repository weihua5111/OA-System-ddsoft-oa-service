package org.flowengine.admin.infrastructure.market.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.domain.model.market.entity.MarketAppClassifyEntity;

/**
 * 应用市场-应用分类Mapper接口
 *
 * @author 陈伟华
 */
@Mapper
public interface MarketAppClassifyMapper extends BaseMapper<MarketAppClassifyEntity> {

    /**
     * 根据父ID查询子分类
     */
    java.util.List<MarketAppClassifyEntity> selectByParentId(@Param("parentId") Long parentId);

    /**
     * 根据编码查询
     */
    MarketAppClassifyEntity selectByCode(@Param("code") String code);

    /**
     * 统计子分类数量
     */
    Integer countByParentId(@Param("parentId") Long parentId);
}
