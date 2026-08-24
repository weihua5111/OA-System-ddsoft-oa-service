package org.flowengine.admin.infrastructure.personnel.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.admin.domain.model.personnel.entity.EmployeeWorkPO;

import java.util.List;

/**
 * 员工工作经历Mapper
 */
@Mapper
public interface EmployeeWorkMapper extends BaseMapper<EmployeeWorkPO> {

    @Select("SELECT id, employee_id, company_name, post_name, start_date, end_date, description, sort_order, create_by, create_time, update_by, update_time, del_flag, tenant_code FROM oa_employee_work WHERE del_flag = '0' AND employee_id = #{employeeId} ORDER BY sort_order, start_date DESC")
    List<EmployeeWorkPO> selectWorkByEmployeeId(@Param("employeeId") String employeeId);

    @Update("UPDATE oa_employee_work SET del_flag = '1' WHERE employee_id = #{employeeId}")
    int deleteWorkByEmployeeId(@Param("employeeId") String employeeId);
}
