package org.flowengine.filemanager.infrastructure.filemanager.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeDataSelectorUserPO;

import java.util.List;

/**
 * 20260603-数据选择器用户 Mapper
 * 对应j系统 HaoFileDataSelectorUserDao
 */
@Mapper
public interface FeDataSelectorUserMapper {

    /**
     * 20260603-根据ID查询
     */
    FeDataSelectorUserPO selectById(@Param("id") Long id);

    /**
     * 20260603-根据选择器ID查询授权用户列表
     */
    List<FeDataSelectorUserPO> selectBySelectorId(@Param("selectorId") Long selectorId);

    /**
     * 20260603-根据选择器ID和用户ID查询
     */
    FeDataSelectorUserPO selectBySelectorAndUser(@Param("selectorId") Long selectorId, @Param("userId") String userId);

    /**
     * 20260603-查询用户有权限的选择器列表
     */
    List<Long> selectSelectorsByUserId(@Param("userId") String userId);

    /**
     * 20260603-插入用户授权
     */
    int insert(FeDataSelectorUserPO po);

    /**
     * 20260603-批量插入用户授权
     */
    int batchInsert(@Param("list") List<FeDataSelectorUserPO> list);

    /**
     * 20260603-更新用户授权
     */
    int updateById(FeDataSelectorUserPO po);

    /**
     * 20260603-删除用户授权
     */
    int deleteById(@Param("id") Long id);

    /**
     * 20260603-根据选择器ID删除所有用户授权
     */
    int deleteBySelectorId(@Param("selectorId") Long selectorId);

    /**
     * 20260603-根据选择器ID和用户ID删除
     */
    int deleteBySelectorAndUser(@Param("selectorId") Long selectorId, @Param("userId") String userId);
}
