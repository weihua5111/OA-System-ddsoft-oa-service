package org.flowengine.admin.facade;

import org.flowengine.admin.facade.dto.EmployeeDTO;
import org.flowengine.admin.facade.dto.EmployeeQueryDTO;
import org.flowengine.common.result.PageResult;

import java.util.List;
import java.util.Map;

/**
 * 人员管理门面接口
 * <p>
 * 隔离外部依赖，提供稳定的内部接口
 * 封装人员档案、工作经历、家庭成员等查询操作
 *
 * @author ChenWeihua
 * @date 2026-04-05
 */
public interface AdminPersonnelFacade {

    /**
     * 分页查询员工列表
     *
     * @param query 查询条件
     * @return 分页结果
     */
    PageResult<EmployeeDTO> listEmployees(EmployeeQueryDTO query);

    /**
     * 根据ID查询员工详情
     *
     * @param id 员工ID
     * @return 员工详情
     */
    EmployeeDTO getEmployeeById(String id);

    /**
     * 根据用户ID查询员工
     *
     * @param userId 用户ID
     * @return 员工详情
     */
    EmployeeDTO getEmployeeByUserId(Long userId);

    /**
     * 获取员工统计数据
     *
     * @return 统计信息
     */
    Map<String, Object> getEmployeeStats();

    /**
     * 查询工作经历列表
     *
     * @param employeeId 员工ID
     * @return 工作经历列表
     */
    List<Map<String, Object>> listWorkExperience(String employeeId);

    /**
     * 查询家庭成员列表
     *
     * @param employeeId 员工ID
     * @return 家庭成员列表
     */
    List<Map<String, Object>> listFamilyMembers(String employeeId);
}
