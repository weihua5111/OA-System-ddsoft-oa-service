package org.flowengine.admin.domain.model.personnel.repository;

import org.flowengine.admin.domain.model.personnel.entity.EmployeeEducationPO;

import java.util.List;
import java.util.Optional;

/**
 * 员工学历信息仓储接口
 *
 * 开发时间：2026-09-04
 * 职责：定义员工学历信息的数据访问接口
 */
public interface EmployeeEducationRepository {

    /**
     * 根据ID查询学历信息
     *
     * @param id ID
     * @return 学历信息实体
     */
    Optional<EmployeeEducationPO> findById(String id);

    /**
     * 根据员工ID查询学历信息列表
     *
     * @param employeeId 员工ID
     * @return 学历信息列表
     */
    List<EmployeeEducationPO> selectByEmployeeId(String employeeId);

    /**
     * 保存学历信息
     *
     * @param education 学历信息实体
     * @return 是否保存成功
     */
    boolean insert(EmployeeEducationPO education);

    /**
     * 更新学历信息
     *
     * @param education 学历信息实体
     * @return 是否更新成功
     */
    boolean updateById(EmployeeEducationPO education);

    /**
     * 根据ID删除学历信息
     *
     * @param id ID
     * @return 是否删除成功
     */
    boolean deleteById(String id);
}
