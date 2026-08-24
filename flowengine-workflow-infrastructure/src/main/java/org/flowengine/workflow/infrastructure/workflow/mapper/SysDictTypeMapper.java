package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.workflow.infrastructure.workflow.persistence.SysDictTypePO;
import java.util.List;

/**
 * 字典类型Mapper
 */
@Mapper
public interface SysDictTypeMapper extends BaseMapper<SysDictTypePO> {

    @Select("SELECT dict_id, dict_name, dict_type, status, create_by, create_time, update_by, update_time, remark " +
            "FROM sys_dict_type WHERE status = '0'")
    List<SysDictTypePO> selectAllActive();
}
