package org.flowengine.admin.infrastructure.personnel.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.admin.domain.model.personnel.entity.EmployeePO;
import org.flowengine.admin.web.personnel.dto.EmployeeQueryDTO;

import java.util.List;

/**
 * 员工 Mapper
 *
 * @author 陈伟华
 */
@Mapper
public interface EmployeeMapper extends BaseMapper<EmployeePO> {

    @Select("SELECT id, user_id, personnel_name, login_name, phone, email, gender, nation, birthday, id_card, native_place, marital_status, political_status, education, graduate_school, major, no, department_id, department_name, post_name, post_level, entry_date, on_job_status, user_type, user_role, contract_type, contract_start, contract_end, salary, avatar_url, sort_order, allow_login, status, create_by, create_time, update_by, update_time, del_flag, tenant_code FROM oa_employee WHERE del_flag = '0' ORDER BY sort_order, create_time DESC")
    List<EmployeePO> selectAll();

    @Select("SELECT id, user_id, personnel_name, login_name, phone, email, gender, nation, birthday, id_card, native_place, marital_status, political_status, education, graduate_school, major, no, department_id, department_name, post_name, post_level, entry_date, on_job_status, user_type, user_role, contract_type, contract_start, contract_end, salary, avatar_url, sort_order, allow_login, status, create_by, create_time, update_by, update_time, del_flag, tenant_code FROM oa_employee WHERE id = #{id} AND del_flag = '0'")
    EmployeePO selectById(@Param("id") String id);

    @Select("SELECT id, user_id, personnel_name, login_name, phone, email, gender, nation, birthday, id_card, native_place, marital_status, political_status, education, graduate_school, major, no, department_id, department_name, post_name, post_level, entry_date, on_job_status, user_type, user_role, contract_type, contract_start, contract_end, salary, avatar_url, sort_order, allow_login, status, create_by, create_time, update_by, update_time, del_flag, tenant_code FROM oa_employee WHERE del_flag = '0' AND (personnel_name LIKE CONCAT('%', #{keyword}, '%') OR no LIKE CONCAT('%', #{keyword}, '%') OR phone LIKE CONCAT('%', #{keyword}, '%')) ORDER BY create_time DESC")
    List<EmployeePO> selectByKeyword(@Param("keyword") String keyword);

    @Select("SELECT id, user_id, personnel_name, login_name, phone, email, gender, nation, birthday, id_card, native_place, marital_status, political_status, education, graduate_school, major, no, department_id, department_name, post_name, post_level, entry_date, on_job_status, user_type, user_role, contract_type, contract_start, contract_end, salary, avatar_url, sort_order, allow_login, status, create_by, create_time, update_by, update_time, del_flag, tenant_code FROM oa_employee WHERE del_flag = '0' AND department_id = #{deptId} ORDER BY create_time DESC")
    List<EmployeePO> selectByDeptId(@Param("deptId") Long deptId);

    @Update("UPDATE oa_employee SET del_flag = '1' WHERE id = #{id}")
    int deleteById(@Param("id") String id);

    @Select("SELECT COUNT(*) FROM oa_employee WHERE del_flag = '0' AND on_job_status = #{status}")
    long countByStatus(@Param("status") String status);

    @Select("SELECT COUNT(*) FROM oa_employee WHERE del_flag = '0' AND entry_date >= #{startDate}")
    long countByEntryDate(@Param("startDate") String startDate);

    /**
     * 分页查询
     */
    List<EmployeePO> selectByQuery(@Param("query") EmployeeQueryDTO query);

    /**
     * 统计总数
     */
    Long countByQuery(@Param("query") EmployeeQueryDTO query);
}
