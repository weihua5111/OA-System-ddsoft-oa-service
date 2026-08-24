package org.flowengine.admin.infrastructure.personnel.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.*;
import org.flowengine.admin.domain.model.personnel.entity.EmployeeWorkPO;
import org.flowengine.admin.domain.model.personnel.entity.WageItemPO;
import org.flowengine.admin.domain.model.personnel.entity.WagePO;

import java.util.List;

@Mapper
public interface WageMapper extends BaseMapper<WagePO> {

    // ==================== 工资单操作 ====================

    @Select("<script>" +
            "SELECT id, wage_no, title, wage_month, total_count, total_amount, status, " +
            "publish_time, publish_by, publish_by_name, description, attachments, " +
            "create_by, create_time, update_by, update_time, del_flag, tenant_code " +
            "FROM oa_wage WHERE del_flag = '0' ORDER BY create_time DESC" +
            "</script>")
    List<WagePO> selectAll();

    @Select("<script>" +
            "SELECT id, wage_no, title, wage_month, total_count, total_amount, status, " +
            "publish_time, publish_by, publish_by_name, description, attachments, " +
            "create_by, create_time, update_by, update_time, del_flag, tenant_code " +
            "FROM oa_wage WHERE del_flag = '0' AND status = #{status} ORDER BY create_time DESC" +
            "</script>")
    List<WagePO> selectByStatus(@Param("status") String status);

    @Select("<script>" +
            "SELECT id, wage_no, title, wage_month, total_count, total_amount, status, " +
            "publish_time, publish_by, publish_by_name, description, attachments, " +
            "create_by, create_time, update_by, update_time, del_flag, tenant_code " +
            "FROM oa_wage WHERE id = #{id} AND del_flag = '0'" +
            "</script>")
    WagePO selectById(@Param("id") String id);

    @Update("<script>" +
            "UPDATE oa_wage SET del_flag = '1' WHERE id = #{id}" +
            "</script>")
    int deleteById(@Param("id") String id);

    // ==================== 工资明细操作 ====================

    @Select("<script>" +
            "SELECT id, wage_id, employee_id, personnel_name, phone, department_id, department_name, " +
            "year, month, base_pay, merit_pay, bonus, overtime_pay, meal_allowance, traffic_allowance, " +
            "communication_allowance, position_allowance, full_attendance_allowance, other_allowance, " +
            "attendance_days, late_deduction, absence_deduction, punishment, absence_deduct, " +
            "social_security, provident_fund, individual_tax, other_deduction, net_pay, real_pay, status, " +
            "create_by, create_time, update_by, update_time, del_flag, tenant_code " +
            "FROM oa_wage_item WHERE del_flag = '0' AND wage_id = #{wageId} ORDER BY create_time DESC" +
            "</script>")
    List<WageItemPO> selectItemsByWageId(@Param("wageId") String wageId);

    @Select("<script>" +
            "SELECT id, wage_id, employee_id, personnel_name, phone, department_id, department_name, " +
            "year, month, base_pay, merit_pay, bonus, overtime_pay, meal_allowance, traffic_allowance, " +
            "communication_allowance, position_allowance, full_attendance_allowance, other_allowance, " +
            "attendance_days, late_deduction, absence_deduction, punishment, absence_deduct, " +
            "social_security, provident_fund, individual_tax, other_deduction, net_pay, real_pay, status, " +
            "create_by, create_time, update_by, update_time, del_flag, tenant_code " +
            "FROM oa_wage_item WHERE del_flag = '0' AND employee_id = #{employeeId} ORDER BY year DESC, month DESC" +
            "</script>")
    List<WageItemPO> selectItemsByEmployeeId(@Param("employeeId") String employeeId);

    @Select("<script>" +
            "SELECT id, wage_id, employee_id, personnel_name, phone, department_id, department_name, " +
            "year, month, base_pay, merit_pay, bonus, overtime_pay, meal_allowance, traffic_allowance, " +
            "communication_allowance, position_allowance, full_attendance_allowance, other_allowance, " +
            "attendance_days, late_deduction, absence_deduction, punishment, absence_deduct, " +
            "social_security, provident_fund, individual_tax, other_deduction, net_pay, real_pay, status, " +
            "create_by, create_time, update_by, update_time, del_flag, tenant_code " +
            "FROM oa_wage_item WHERE id = #{id} AND del_flag = '0'" +
            "</script>")
    WageItemPO selectItemById(@Param("id") String id);

    @Update("<script>" +
            "UPDATE oa_wage_item SET del_flag = '1' WHERE wage_id = #{wageId}" +
            "</script>")
    int deleteItemsByWageId(@Param("wageId") String wageId);

    @Insert("<script>" +
            "INSERT INTO oa_wage_item (id, wage_id, employee_id, personnel_name, phone, department_id, department_name, " +
            "year, month, base_pay, merit_pay, bonus, overtime_pay, meal_allowance, traffic_allowance, " +
            "communication_allowance, position_allowance, full_attendance_allowance, other_allowance, " +
            "attendance_days, late_deduction, absence_deduction, punishment, absence_deduct, " +
            "social_security, provident_fund, individual_tax, other_deduction, net_pay, real_pay, status, " +
            "create_by, create_time, update_by, update_time, del_flag, tenant_code) " +
            "VALUES (#{id}, #{wageId}, #{employeeId}, #{personnelName}, #{phone}, #{departmentId}, #{departmentName}, " +
            "#{year}, #{month}, #{basePay}, #{meritPay}, #{bonus}, #{overtimePay}, #{mealAllowance}, #{trafficAllowance}, " +
            "#{communicationAllowance}, #{positionAllowance}, #{fullAttendanceAllowance}, #{otherAllowance}, " +
            "#{attendanceDays}, #{lateDeduction}, #{absenceDeduction}, #{punishment}, #{absenceDeduct}, " +
            "#{socialSecurity}, #{providentFund}, #{individualTax}, #{otherDeduction}, #{netPay}, #{realPay}, #{status}, " +
            "#{createBy}, #{createTime}, #{updateBy}, #{updateTime}, #{delFlag}, #{tenantCode})" +
            "</script>")
    int insertItem(WageItemPO item);

    @Update("<script>" +
            "UPDATE oa_wage_item SET " +
            "wage_id=#{wageId}, employee_id=#{employeeId}, personnel_name=#{personnelName}, phone=#{phone}, " +
            "department_id=#{departmentId}, department_name=#{departmentName}, " +
            "year=#{year}, month=#{month}, base_pay=#{basePay}, merit_pay=#{meritPay}, bonus=#{bonus}, " +
            "overtime_pay=#{overtimePay}, meal_allowance=#{mealAllowance}, traffic_allowance=#{trafficAllowance}, " +
            "communication_allowance=#{communicationAllowance}, position_allowance=#{positionAllowance}, " +
            "full_attendance_allowance=#{fullAttendanceAllowance}, other_allowance=#{otherAllowance}, " +
            "attendance_days=#{attendanceDays}, late_deduction=#{lateDeduction}, absence_deduction=#{absenceDeduction}, " +
            "punishment=#{punishment}, absence_deduct=#{absenceDeduct}, " +
            "social_security=#{socialSecurity}, provident_fund=#{providentFund}, individual_tax=#{individualTax}, " +
            "other_deduction=#{otherDeduction}, net_pay=#{netPay}, real_pay=#{realPay}, status=#{status}, " +
            "update_by=#{updateBy}, update_time=#{updateTime} " +
            "WHERE id=#{id}" +
            "</script>")
    int updateItemById(WageItemPO item);

    @Update("<script>" +
            "UPDATE oa_wage_item SET del_flag = '1' WHERE id = #{id}" +
            "</script>")
    int deleteItemById(@Param("id") String id);
}
