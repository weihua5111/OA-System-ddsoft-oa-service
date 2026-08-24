package org.flowengine.appbusiness.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.business.domain.po.FeBusinessConfigCategoryPO;

/**
 * 业务配置分类Mapper接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface FeBusinessConfigCategoryMapper extends BaseMapper<FeBusinessConfigCategoryPO> {

    /**
     * 分页查询分类列表
     */
    IPage<FeBusinessConfigCategoryPO> selectCategoryPage(Page<FeBusinessConfigCategoryPO> page, @Param("parentId") Long parentId);

    /**
     * 根据ID查询分类详情
     */
    FeBusinessConfigCategoryPO selectCategoryById(@Param("id") Long id);

    /**
     * 根据分类编码查询
     */
    FeBusinessConfigCategoryPO selectCategoryByCode(@Param("categoryCode") String categoryCode);

    /**
     * 查询父分类下的子分类数量
     */
    Integer selectChildCountByParentId(@Param("parentId") Long parentId);
}
