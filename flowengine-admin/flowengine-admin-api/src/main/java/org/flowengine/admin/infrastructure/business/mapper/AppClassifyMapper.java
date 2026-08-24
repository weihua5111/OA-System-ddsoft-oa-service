package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.domain.model.business.entity.AppClassifyEntity;

import java.util.List;

/**
 * 应用分类Mapper
 */
@Mapper
public interface AppClassifyMapper extends BaseMapper<AppClassifyEntity> {

    /**
     * 查询所有显示的分类
     */
    List<AppClassifyEntity> selectShowList();

    /**
     * 根据父级ID查询子分类
     */
    List<AppClassifyEntity> selectByParentId(Long parentId);

    /**
     * 根据ID查询分类
     */
    AppClassifyEntity selectById(@Param("id") Long id);

    /**
     * 根据ID字符串查询分类（避免大数字精度丢失）
     */
    AppClassifyEntity selectByIdStr(@Param("idStr") String idStr);

    /**
     * 根据编码查询记录列表
     */
    List<AppClassifyEntity> selectByCode(@Param("classifyCode") String classifyCode);

    /**
     * 根据名称查询记录列表
     */
    List<AppClassifyEntity> selectByName(@Param("classifyName") String classifyName);
}
