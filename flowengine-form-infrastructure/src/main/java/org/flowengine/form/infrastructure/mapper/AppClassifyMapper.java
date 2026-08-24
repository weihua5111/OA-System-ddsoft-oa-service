package org.flowengine.form.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.infrastructure.form.persistence.AppClassifyPO;

import java.util.List;

/**
 * 应用分类 Mapper
 *
 * @author 陈伟华
 */
public interface AppClassifyMapper extends BaseMapper<AppClassifyPO> {

    /**
     * 根据ID查询分类
     */
    AppClassifyPO selectById(@Param("id") String id);

    /**
     * 查询所有分类
     */
    List<AppClassifyPO> selectAll();

    /**
     * 根据父ID查询子类
     */
    List<AppClassifyPO> selectByParentId(@Param("parentId") String parentId);

    /**
     * 根据ID列表查询
     */
    List<AppClassifyPO> selectByIds(@Param("ids") List<String> ids);

    /**
     * 查询所有分类（用于树形构建）
     */
    List<AppClassifyPO> selectAllForTree();

    /**
     * 根据父ID统计子分类数量
     */
    long countByParentId(@Param("parentId") String parentId);
}
