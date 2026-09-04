package org.flowengine.admin.domain.model.personnel.repository;

import org.flowengine.admin.domain.model.personnel.entity.WageItemPO;
import org.flowengine.admin.domain.model.personnel.entity.WagePO;

import java.util.List;
import java.util.Optional;

/**
 * 工资单仓储接口
 *
 * 开发时间：2026-09-04
 * 职责：定义工资单的数据访问接口
 */
public interface WageRepository {

    /**
     * 根据ID查询工资单
     *
     * @param id 工资单ID
     * @return 工资单实体
     */
    Optional<WagePO> findById(String id);

    /**
     * 根据状态查询工资单
     *
     * @param status 状态
     * @return 工资单列表
     */
    List<WagePO> selectByStatus(String status);

    /**
     * 查询所有工资单
     *
     * @return 工资单列表
     */
    List<WagePO> selectAll();

    /**
     * 根据工资单ID查询工资明细
     *
     * @param wageId 工资单ID
     * @return 工资明细列表
     */
    List<WageItemPO> selectItemsByWageId(String wageId);

    /**
     * 根据员工ID查询工资明细
     *
     * @param employeeId 员工ID
     * @return 工资明细列表
     */
    List<WageItemPO> selectItemsByEmployeeId(String employeeId);

    /**
     * 根据ID查询工资明细
     *
     * @param id 工资明细ID
     * @return 工资明细实体
     */
    Optional<WageItemPO> selectItemById(String id);

    /**
     * 保存工资单
     *
     * @param wage 工资单实体
     * @return 是否保存成功
     */
    boolean insert(WagePO wage);

    /**
     * 更新工资单
     *
     * @param wage 工资单实体
     * @return 是否更新成功
     */
    boolean updateById(WagePO wage);

    /**
     * 根据ID删除工资单
     *
     * @param id 工资单ID
     * @return 是否删除成功
     */
    boolean deleteById(String id);

    /**
     * 根据工资单ID删除工资明细
     *
     * @param wageId 工资单ID
     * @return 是否删除成功
     */
    boolean deleteItemsByWageId(String wageId);

    /**
     * 保存工资明细
     *
     * @param item 工资明细实体
     * @return 是否保存成功
     */
    boolean insertItem(WageItemPO item);

    /**
     * 更新工资明细
     *
     * @param item 工资明细实体
     * @return 是否更新成功
     */
    boolean updateItemById(WageItemPO item);
}
