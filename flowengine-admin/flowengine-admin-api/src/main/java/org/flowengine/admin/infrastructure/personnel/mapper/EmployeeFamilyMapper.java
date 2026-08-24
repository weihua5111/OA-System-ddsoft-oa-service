package org.flowengine.admin.infrastructure.personnel.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.admin.domain.model.personnel.entity.EmployeeFamilyPO;

import java.util.List;

/**
 * 员工家庭成员Mapper
 */
@Mapper
public interface EmployeeFamilyMapper extends BaseMapper<EmployeeFamilyPO> {

    @Select("SELECT id, employee_id, name, relation, phone, birthday, work_unit, sort_order, create_by, create_time, update_by, update_time, del_flag, tenant_code FROM oa_employee_family WHERE del_flag = '0' AND employee_id = #{employeeId} ORDER BY sort_order")
    List<EmployeeFamilyPO> selectFamilyByEmployeeId(@Param("employeeId") String employeeId);

    @Update("UPDATE oa_employee_family SET del_flag = '1' WHERE employee_id = #{employeeId}")
    int deleteFamilyByEmployeeId(@Param("employeeId") String employeeId);
}
