package org.flowengine.filemanager.infrastructure.filemanager.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeDataSelectorUserPO;

import java.util.List;

/**
 * Mapper
 * 对应j系统 HaoFileDataSelectorUserDao
 */
@Mapper
public interface FeDataSelectorUserMapper {

    /**
     */
    FeDataSelectorUserPO selectById(@Param("id") Long id);

    /**
     */
    List<FeDataSelectorUserPO> selectBySelectorId(@Param("selectorId") Long selectorId);

    /**
     */
    FeDataSelectorUserPO selectBySelectorAndUser(@Param("selectorId") Long selectorId, @Param("userId") String userId);

    /**
     */
    List<Long> selectSelectorsByUserId(@Param("userId") String userId);

    /**
     */
    int insert(FeDataSelectorUserPO po);

    /**
     */
    int batchInsert(@Param("list") List<FeDataSelectorUserPO> list);

    /**
     */
    int updateById(FeDataSelectorUserPO po);

    /**
     */
    int deleteById(@Param("id") Long id);

    /**
     */
    int deleteBySelectorId(@Param("selectorId") Long selectorId);

    /**
     */
    int deleteBySelectorAndUser(@Param("selectorId") Long selectorId, @Param("userId") String userId);
}
