package org.flowengine.admin.infrastructure.business.special.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.admin.domain.model.business.special.entity.SpecialDataFilePO;

import java.util.List;

/**
 * 专题资料文件 Mapper
 *
 * @author 陈伟华
 */
@Mapper
public interface SpecialDataFileMapper extends BaseMapper<SpecialDataFilePO> {

    @Select("SELECT id, special_id, file_name, file_path, file_size, file_type, sort_order, special_type, create_time, del_flag " +
            "FROM oa_special_data_file WHERE special_id = #{specialId} AND del_flag = '0' ORDER BY sort_order")
    List<SpecialDataFilePO> selectBySpecialId(@Param("specialId") String specialId);
}
