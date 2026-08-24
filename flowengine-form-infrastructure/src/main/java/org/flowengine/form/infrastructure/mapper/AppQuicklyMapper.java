package org.flowengine.form.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.infrastructure.form.persistence.AppQuicklyPO;

import java.util.List;

/**
 * 快捷应用 Mapper
 *
 * @author 陈伟华
 */
public interface AppQuicklyMapper extends BaseMapper<AppQuicklyPO> {

    /**
     * 查询所有快捷应用
     */
    List<AppQuicklyPO> selectAll();

    /**
     * 根据用户ID查询快捷应用
     */
    List<AppQuicklyPO> selectByUserId(@Param("userId") String userId);

    /**
     * 根据用户ID删除快捷应用
     */
    int deleteByUserId(@Param("userId") String userId);

    /**
     * 根据用户ID删除所有快捷应用
     */
    int deleteAllByUserId(@Param("userId") String userId);

    /**
     * 根据用户ID和应用ID删除
     */
    int deleteByUserIdAndAppId(@Param("userId") String userId, @Param("appId") String appId);

    /**
     * 检查是否存在
     */
    int countByUserIdAndAppId(@Param("userId") String userId, @Param("appId") String appId);
}
