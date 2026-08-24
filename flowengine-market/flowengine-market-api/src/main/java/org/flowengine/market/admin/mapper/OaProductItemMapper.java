package org.flowengine.market.admin.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.market.admin.domain.bo.OaProductItemBo;
import org.flowengine.market.admin.domain.entity.OaProductItem;

/**
 * 产品项 Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface OaProductItemMapper extends BaseMapper<OaProductItem> {

    /**
     * 分页查询产品项列表
     *
     * @param page 分页对象
     * @param bo 查询条件
     * @return 产品项分页列表
     */
    IPage<OaProductItem> selectPage(IPage<OaProductItem> page, @Param("bo") OaProductItemBo bo);
}
