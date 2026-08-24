package org.flowengine.form.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.infrastructure.form.persistence.AppClassifyPermissionPO;

import java.util.List;

/**
 * 应用分类权限 Mapper
 *
 * @author 陈伟华
 */
public interface AppClassifyPermissionMapper extends BaseMapper<AppClassifyPermissionPO> {

    /**
     * 根据分类ID查询权限
     */
    List<AppClassifyPermissionPO> selectByClassifyId(@Param("classifyId") String classifyId);

    /**
     * 根据分类ID删除权限
     */
    int deleteByClassifyId(@Param("classifyId") String classifyId);

    /**
     * 批量插入权限
     */
    int insertBatch(@Param("list") List<AppClassifyPermissionPO> list);
}
