package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.workflow.infrastructure.workflow.persistence.UserStampPngPO;

import java.util.List;

/**
 * 用户签章图片Mapper - 对应 fe_wf_user_stamp_png 表
 */
@Mapper
public interface UserStampPngMapper extends BaseMapper<UserStampPngPO> {

    /**
     * 根据用户ID查询签章列表
     */
    List<UserStampPngPO> selectListByUserId(@Param("userId") String userId);

    /**
     * 根据用户ID查询默认签章
     */
    UserStampPngPO selectDefaultByUserId(@Param("userId") String userId);

    /**
     * 根据ID查询签章
     */
    UserStampPngPO selectById(@Param("id") Long id);

    /**
     * 更新签章
     */
    int updateById(@Param("id") Long id, @Param("stampName") String stampName, @Param("isDefault") Integer isDefault);

    /**
     * 清除用户默认签章
     */
    int clearDefaultByUserId(@Param("userId") String userId);

    /**
     * 设置默认签章
     */
    int setDefaultById(@Param("id") Long id);

    /**
     * 删除签章
     */
    int deleteById(@Param("id") Long id);

    /**
     * 根据ID和用户ID删除签章
     */
    int deleteByIdAndUserId(@Param("id") Long id, @Param("userId") String userId);
}
