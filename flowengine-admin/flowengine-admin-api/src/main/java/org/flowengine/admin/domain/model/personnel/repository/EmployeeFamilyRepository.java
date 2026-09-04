package org.flowengine.admin.domain.model.personnel.repository;

import org.flowengine.admin.domain.model.personnel.entity.EmployeeFamilyPO;

import java.util.List;
import java.util.Optional;

/**
 * 员工家庭成员仓储接口
 *
 * 开发时间：2026-09-04
 * 职责：定义员工家庭成员的数据访问接口
 */
public interface EmployeeFamilyRepository {

    /**
     * 根据ID查询家庭成员
     *
     * @param id ID
     * @return 家庭成员实体
     */
    Optional<EmployeeFamilyPO> findById(String id);

    /**
     * 根据员工ID查询家庭成员列表
     *
     * @param employeeId 员工ID
     * @return 家庭成员列表
     */
    List<EmployeeFamilyPO> selectFamilyByEmployeeId(String employeeId);

    /**
     * 保存家庭成员
     *
     * @param family 家庭成员实体
     * @return 是否保存成功
     */
    boolean insert(EmployeeFamilyPO family);

    /**
     * 更新家庭成员
     *
     * @param family 家庭成员实体
     * @return 是否更新成功
     */
    boolean updateById(EmployeeFamilyPO family);

    /**
     * 根据ID删除家庭成员
     *
     * @param id ID
     * @return 是否删除成功
     */
    boolean deleteById(String id);

    /**
     * 根据员工ID删除家庭成员
     *
     * @param employeeId 员工ID
     * @return 是否删除成功
     */
    boolean deleteFamilyByEmployeeId(String employeeId);
}
