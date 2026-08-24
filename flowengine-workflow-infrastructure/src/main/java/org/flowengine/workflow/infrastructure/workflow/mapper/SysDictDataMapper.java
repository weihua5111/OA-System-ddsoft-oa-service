package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.workflow.infrastructure.workflow.persistence.SysDictDataPO;
import java.util.List;

/**
 * 字典数据Mapper
 */
@Mapper
public interface SysDictDataMapper extends BaseMapper<SysDictDataPO> {

    @Select("SELECT dict_code, dict_type, dict_label, dict_value, dict_sort, css_class, list_class, " +
            "is_default, status, create_by, create_time, update_by, update_time, remark " +
            "FROM sys_dict_data WHERE dict_type = #{dictType} AND status = '0' ORDER BY dict_sort")
    List<SysDictDataPO> selectByDictType(@Param("dictType") String dictType);
}
