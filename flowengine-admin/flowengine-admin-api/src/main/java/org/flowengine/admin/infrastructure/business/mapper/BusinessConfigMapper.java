package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.apache.ibatis.annotations.Delete;
import org.flowengine.admin.domain.model.business.entity.BusinessConfig;

import java.util.List;

/**
 * 业务配置Mapper接口（工资/合同/人事/实习）
 */
@Mapper
public interface BusinessConfigMapper extends BaseMapper<BusinessConfig> {

    /**
     * 根据配置类型查询
     */
    @Select("""
        SELECT id, config_type, config_name, year, month, personnel_name, phone, department, post,
               base_pay, merit_pay, bonus, punishment, meal_subsidy, transport_subsidy, commission,
               social_security, personal_tax, accumulation_fund, total_salary,
               contract_title, contract_type, start_time, end_time, number_of_years, probation_time, entry_time,
               content, file_url, state, status, sort, remark, tenant_id,
               create_by, create_time, update_by, update_time, del_flag
        FROM sys_business_config
        WHERE del_flag = 0 AND config_type = #{configType}
        ORDER BY sort, create_time DESC
        """)
    List<BusinessConfig> selectByConfigType(@Param("configType") String configType);

    /**
     * 根据年月查询工资配置
     */
    @Select("""
        SELECT id, config_type, config_name, year, month, personnel_name, phone, department, post,
               base_pay, merit_pay, bonus, punishment, meal_subsidy, transport_subsidy, commission,
               social_security, personal_tax, accumulation_fund, total_salary,
               contract_title, contract_type, start_time, end_time, number_of_years, probation_time, entry_time,
               content, file_url, state, status, sort, remark, tenant_id,
               create_by, create_time, update_by, update_time, del_flag
        FROM sys_business_config
        WHERE del_flag = 0 AND config_type = #{configType} AND year = #{year} AND month = #{month}
        ORDER BY sort, create_time DESC
        """)
    List<BusinessConfig> selectByYearMonth(@Param("configType") String configType,
                                            @Param("year") String year,
                                            @Param("month") String month);

    /**
     * 查询已发布的数据
     */
    @Select("""
        SELECT id, config_type, config_name, year, month, personnel_name, phone, department, post,
               base_pay, merit_pay, bonus, punishment, meal_subsidy, transport_subsidy, commission,
               social_security, personal_tax, accumulation_fund, total_salary,
               contract_title, contract_type, start_time, end_time, number_of_years, probation_time, entry_time,
               content, file_url, state, status, sort, remark, tenant_id,
               create_by, create_time, update_by, update_time, del_flag
        FROM sys_business_config
        WHERE del_flag = 0 AND state = '1'
        ORDER BY sort, create_time DESC
        """)
    List<BusinessConfig> selectPublished();

    /**
     * 根据ID查询
     */
    @Select("""
        SELECT id, config_type, config_name, year, month, personnel_name, phone, department, post,
               base_pay, merit_pay, bonus, punishment, meal_subsidy, transport_subsidy, commission,
               social_security, personal_tax, accumulation_fund, total_salary,
               contract_title, contract_type, start_time, end_time, number_of_years, probation_time, entry_time,
               content, file_url, state, status, sort, remark, tenant_id,
               create_by, create_time, update_by, update_time, del_flag
        FROM sys_business_config
        WHERE id = #{id} AND del_flag = 0
        """)
    BusinessConfig selectById(@Param("id") Long id);

    /**
     * 逻辑删除
     */
    @Update("UPDATE sys_business_config SET del_flag = 1 WHERE id = #{id}")
    int deleteById(@Param("id") Long id);

    /**
     * 批量逻辑删除
     */
    @Update("<script>" +
            "UPDATE sys_business_config SET del_flag = 1 WHERE id IN " +
            "<foreach item='id' collection='ids' open='(' separator=',' close=')'>" +
            "#{id}" +
            "</foreach>" +
            "</script>")
    int deleteByIds(@Param("ids") List<Long> ids);

    /**
     * 批量发布
     */
    @Update("<script>" +
            "UPDATE sys_business_config SET state = '1', update_by = #{updateBy}, update_time = CURRENT_TIMESTAMP " +
            "WHERE id IN " +
            "<foreach item='id' collection='ids' open='(' separator=',' close=')'>" +
            "#{id}" +
            "</foreach>" +
            "</script>")
    int publishByIds(@Param("ids") List<Long> ids, @Param("updateBy") String updateBy);

    /**
     * 根据人员名称查询
     */
    @Select("""
        SELECT id, config_type, config_name, year, month, personnel_name, phone, department, post,
               base_pay, merit_pay, bonus, punishment, meal_subsidy, transport_subsidy, commission,
               social_security, personal_tax, accumulation_fund, total_salary,
               contract_title, contract_type, start_time, end_time, number_of_years, probation_time, entry_time,
               content, file_url, state, status, sort, remark, tenant_id,
               create_by, create_time, update_by, update_time, del_flag
        FROM sys_business_config
        WHERE del_flag = 0 AND personnel_name = #{personnelName}
        ORDER BY create_time DESC
        """)
    List<BusinessConfig> selectByPersonnelName(@Param("personnelName") String personnelName);
}
