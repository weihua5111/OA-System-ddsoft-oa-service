package org.flowengine.admin.infrastructure.business.special.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.admin.domain.model.business.special.entity.SpecialRolePO;

import java.util.List;

/**
 * 专题角色权限 Mapper
 *
 * @author 陈伟华
 */
@Mapper
public interface SpecialRoleMapper extends BaseMapper<SpecialRolePO> {

    @Select("SELECT role_id FROM oa_special_role WHERE special_id = #{specialId} AND del_flag = '0'")
    List<Long> selectRoleIdsBySpecialId(@Param("specialId") String specialId);
}
