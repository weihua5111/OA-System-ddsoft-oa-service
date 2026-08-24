package org.flowengine.library.infrastructure.persistence.library.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.library.infrastructure.persistence.library.po.FeLibCategoryPO;

import java.util.List;

/**
 * 知识库分类 Mapper 接口
 *
 * @author 陈伟华
 */
@Mapper
public interface FeLibCategoryMapper extends BaseMapper<FeLibCategoryPO> {

    /**
     * 查询分类列表
     */
    List<FeLibCategoryPO> selectCategoryList(
            @Param("name") String name,
            @Param("code") String code,
            @Param("parentId") String parentId,
            @Param("type") Integer type,
            @Param("status") Integer status
    );

    /**
     * 根据ID查询分类
     */
    FeLibCategoryPO selectCategoryById(@Param("id") String id);

    /**
     * 新增分类
     */
    int insertCategory(@Param("po") FeLibCategoryPO po);

    /**
     * 更新分类
     */
    int updateCategory(@Param("po") FeLibCategoryPO po);

    /**
     * 删除分类
     */
    int deleteCategory(@Param("id") String id);

    /**
     * 查询所有启用的分类
     */
    List<FeLibCategoryPO> selectAllEnabledCategories(@Param("type") Integer type);
}