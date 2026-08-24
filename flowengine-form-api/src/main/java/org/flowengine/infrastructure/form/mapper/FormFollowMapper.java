package org.flowengine.infrastructure.form.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.infrastructure.form.persistence.FormFollowPO;

import java.util.List;

/**
 * 20260328-陈伟华-表单关注 Mapper 接口
 * 
 * 20260605-陈伟华-修复：form_id 在数据库中是 varchar(64) 类型
 */
@Mapper
public interface FormFollowMapper extends BaseMapper<FormFollowPO> {

    /**
     * 20260328-陈伟华-根据用户ID查询关注的表单ID列表
     */
    List<String> selectFormIdsByUserId(@Param("userId") String userId);

    /**
     * 20260328-陈伟华-检查用户是否关注某表单
     */
    Integer existsByFormIdAndUserId(@Param("formId") String formId, @Param("userId") String userId);

    /**
     * 20260328-陈伟华-取消关注
     */
    int deleteByFormIdAndUserId(@Param("formId") String formId, @Param("userId") String userId);
}
