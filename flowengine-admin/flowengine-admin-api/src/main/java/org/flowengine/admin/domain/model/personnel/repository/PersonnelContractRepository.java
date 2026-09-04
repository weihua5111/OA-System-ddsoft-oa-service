package org.flowengine.admin.domain.model.personnel.repository;

import org.flowengine.admin.domain.model.personnel.entity.PersonnelContractPO;
import org.flowengine.admin.web.personnel.dto.ContractQueryDTO;

import java.util.List;
import java.util.Optional;

/**
 * 人事合同仓储接口
 *
 * 开发时间：2026-09-04
 * 职责：定义人事合同的数据访问接口
 */
public interface PersonnelContractRepository {

    /**
     * 根据ID查询合同
     *
     * @param id 合同ID
     * @return 合同实体
     */
    Optional<PersonnelContractPO> findById(String id);

    /**
     * 根据查询条件查询合同列表
     *
     * @param query 查询条件
     * @return 合同列表
     */
    List<PersonnelContractPO> selectByQuery(ContractQueryDTO query);

    /**
     * 根据查询条件统计合同数量
     *
     * @param query 查询条件
     * @return 数量
     */
    Long countByQuery(ContractQueryDTO query);

    /**
     * 根据关键字查询合同
     *
     * @param keyword 关键字
     * @return 合同列表
     */
    List<PersonnelContractPO> selectByKeyword(String keyword);

    /**
     * 根据部门ID查询合同
     *
     * @param departmentId 部门ID
     * @return 合同列表
     */
    List<PersonnelContractPO> selectByDepartmentId(Long departmentId);

    /**
     * 根据状态查询合同
     *
     * @param status 状态
     * @return 合同列表
     */
    List<PersonnelContractPO> selectByStatus(String status);

    /**
     * 查询所有合同
     *
     * @return 合同列表
     */
    List<PersonnelContractPO> selectAll();

    /**
     * 保存合同
     *
     * @param contract 合同实体
     * @return 是否保存成功
     */
    boolean insert(PersonnelContractPO contract);

    /**
     * 更新合同
     *
     * @param contract 合同实体
     * @return 是否更新成功
     */
    boolean updateById(PersonnelContractPO contract);

    /**
     * 根据ID删除合同
     *
     * @param id 合同ID
     * @return 是否删除成功
     */
    boolean deleteById(String id);

    /**
     * 根据员工ID查询合同
     *
     * @param employeeId 员工ID
     * @return 合同列表
     */
    List<PersonnelContractPO> selectByEmployeeId(String employeeId);

    /**
     * 查询最大合同编号
     *
     * @return 最大合同编号
     */
    String selectMaxContractNo();
}
