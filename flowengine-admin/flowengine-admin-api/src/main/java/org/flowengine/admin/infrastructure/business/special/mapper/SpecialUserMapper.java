package org.flowengine.admin.infrastructure.business.special.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.admin.domain.model.business.special.entity.SpecialUserPO;

import java.util.List;

/**
 * 专题用户权限 Mapper
 *
 * @author 陈伟华
 */
@Mapper
public interface SpecialUserMapper extends BaseMapper<SpecialUserPO> {

    @Select("SELECT user_id FROM oa_special_user WHERE special_id = #{specialId} AND del_flag = '0'")
    List<Long> selectUserIdsBySpecialId(@Param("specialId") String specialId);

    @Select("SELECT special_id FROM oa_special_user WHERE user_id = #{userId} AND del_flag = '0'")
    List<String> selectSpecialIdsByUserId(@Param("userId") Long userId);
}
