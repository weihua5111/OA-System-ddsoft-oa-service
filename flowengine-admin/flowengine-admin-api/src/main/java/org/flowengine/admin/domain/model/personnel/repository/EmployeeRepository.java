package org.flowengine.admin.domain.model.personnel.repository;

import org.flowengine.admin.domain.model.personnel.entity.EmployeePO;
import org.flowengine.admin.web.personnel.dto.EmployeeQueryDTO;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 员工档案仓储接口
 *
 * 开发时间：2026-09-04
 * 职责：定义员工档案的数据访问接口
 */
public interface EmployeeRepository {

    /**
     * 根据ID查询员工
     *
     * @param id 员工ID
     * @return 员工实体
     */
    Optional<EmployeePO> findById(String id);

    /**
     * 根据查询条件查询员工列表
     *
     * @param query 查询条件
     * @return 员工列表
     */
    List<EmployeePO> selectByQuery(EmployeeQueryDTO query);

    /**
     * 根据查询条件统计员工数量
     *
     * @param query 查询条件
     * @return 数量
     */
    Long countByQuery(EmployeeQueryDTO query);

    /**
     * 根据关键字查询员工
     *
     * @param keyword 关键字
     * @return 员工列表
     */
    List<EmployeePO> selectByKeyword(String keyword);

    /**
     * 根据部门ID查询员工
     *
     * @param deptId 部门ID
     * @return 员工列表
     */
    List<EmployeePO> selectByDeptId(Long deptId);

    /**
     * 查询所有员工
     *
     * @return 员工列表
     */
    List<EmployeePO> selectAll();

    /**
     * 根据状态统计员工数量
     *
     * @param status 状态
     * @return 数量
     */
    Long countByStatus(String status);

    /**
     * 保存员工
     *
     * @param employee 员工实体
     * @return 是否保存成功
     */
    boolean insert(EmployeePO employee);

    /**
     * 更新员工
     *
     * @param employee 员工实体
     * @return 是否更新成功
     */
    boolean updateById(EmployeePO employee);

    /**
     * 根据ID删除员工
     *
     * @param id 员工ID
     * @return 是否删除成功
     */
    boolean deleteById(String id);
}
