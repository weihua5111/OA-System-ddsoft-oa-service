package org.flowengine.admin.infrastructure.business.special.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.admin.domain.model.business.special.entity.SpecialOfficePO;

import java.util.List;

/**
 * 专题部门权限 Mapper
 *
 * @author 陈伟华
 */
@Mapper
public interface SpecialOfficeMapper extends BaseMapper<SpecialOfficePO> {

    @Select("SELECT office_id FROM oa_special_office WHERE special_id = #{specialId} AND del_flag = '0'")
    List<Long> selectOfficeIdsBySpecialId(@Param("specialId") String specialId);
}
