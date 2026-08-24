package org.flowengine.community.infrastructure.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.oa.persistence.OaServiceCategoryPO;

import java.util.List;
import java.util.Map;

/**
 * 服务分类 Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface OaServiceCategoryMapper extends BaseMapper<OaServiceCategoryPO> {

    /**
     * 分页查询分类列表
     */
    IPage<OaServiceCategoryPO> selectCategoryPage(Page<?> page,
                                                  @Param("keyword") String keyword,
                                                  @Param("status") Integer status,
                                                  @Param("parentId") String parentId);

    /**
     * 查询所有启用的分类(树形结构)
     */
    List<OaServiceCategoryPO> selectCategoryTree(@Param("status") Integer status);

    /**
     * 根据父ID查询子分类
     */
    List<OaServiceCategoryPO> selectByParentId(@Param("parentId") String parentId);

    /**
     * 统计分类下服务数量
     */
    Map<String, Object> selectServiceCountByCategory();
}
