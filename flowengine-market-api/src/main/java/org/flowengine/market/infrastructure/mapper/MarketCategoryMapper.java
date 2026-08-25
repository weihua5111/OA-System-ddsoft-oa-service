package org.flowengine.market.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.market.infrastructure.persistence.MarketCategoryPO;

import java.util.List;

/**
 * 分类信息Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface MarketCategoryMapper extends BaseMapper<MarketCategoryPO> {

    /**
     * 按模块查询分类列表
     *
     * @param module 模块标识
     * @return 分类列表
     */
    List<MarketCategoryPO> selectByModule(@Param("module") String module);
}
