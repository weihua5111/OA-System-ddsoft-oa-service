package org.flowengine.home.domain.model.home.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.home.domain.model.home.entity.FeUserGroupPO;

import java.util.List;

/**
 * 20260328-陈伟华-用户分组 Mapper接口
 */
@Mapper
public interface FeUserGroupMapper extends BaseMapper<FeUserGroupPO> {

    /**
     * 20260328-陈伟华-根据用户ID查询分组列表
     */
    List<FeUserGroupPO> selectByUserId(@Param("userId") String userId);

    /**
     * 20260328-陈伟华-根据ID查询分组
     */
    FeUserGroupPO selectById(@Param("id") Long id);

    /**
     * 20260328-陈伟华-插入分组
     */
    int insertGroup(FeUserGroupPO group);

    /**
     * 20260328-陈伟华-更新分组
     */
    int updateGroup(FeUserGroupPO group);

    /**
     * 20260328-陈伟华-删除分组
     */
    int deleteGroup(@Param("id") Long id, @Param("userId") String userId);

    /**
     * 20260328-陈伟华-查询分组数量
     */
    int countByUserId(@Param("userId") String userId);
}
