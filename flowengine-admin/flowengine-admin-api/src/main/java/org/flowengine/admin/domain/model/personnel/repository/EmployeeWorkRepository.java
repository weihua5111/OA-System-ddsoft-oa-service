package org.flowengine.admin.domain.model.personnel.repository;

import org.flowengine.admin.domain.model.personnel.entity.EmployeeWorkPO;

import java.util.List;
import java.util.Optional;

/**
 * 员工工作经历仓储接口
 *
 * 开发时间：2026-09-04
 * 职责：定义员工工作经历的数据访问接口
 */
public interface EmployeeWorkRepository {

    /**
     * 根据ID查询工作经历
     *
     * @param id ID
     * @return 工作经历实体
     */
    Optional<EmployeeWorkPO> findById(String id);

    /**
     * 根据员工ID查询工作经历列表
     *
     * @param employeeId 员工ID
     * @return 工作经历列表
     */
    List<EmployeeWorkPO> selectWorkByEmployeeId(String employeeId);

    /**
     * 保存工作经历
     *
     * @param work 工作经历实体
     * @return 是否保存成功
     */
    boolean insert(EmployeeWorkPO work);

    /**
     * 更新工作经历
     *
     * @param work 工作经历实体
     * @return 是否更新成功
     */
    boolean updateById(EmployeeWorkPO work);

    /**
     * 根据ID删除工作经历
     *
     * @param id ID
     * @return 是否删除成功
     */
    boolean deleteById(String id);

    /**
     * 根据员工ID删除工作经历
     *
     * @param employeeId 员工ID
     * @return 是否删除成功
     */
    boolean deleteWorkByEmployeeId(String employeeId);
}
