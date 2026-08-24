package org.flowengine.admin.facade;

import org.flowengine.admin.facade.dto.WageDTO;
import org.flowengine.admin.facade.dto.WageQueryDTO;
import org.flowengine.common.result.PageResult;

import java.util.List;
import java.util.Map;

/**
 * 工资管理门面接口
 * <p>
 * 隔离外部依赖，提供稳定的内部接口
 * 封装工资单、工资明细等查询操作
 *
 * @author ChenWeihua
 * @date 2026-04-05
 */
public interface AdminSalaryFacade {

    /**
     * 分页查询工资单列表
     *
     * @param query 查询条件
     * @return 分页结果
     */
    PageResult<WageDTO> listWages(WageQueryDTO query);

    /**
     * 根据ID查询工资单详情
     *
     * @param id 工资单ID
     * @return 工资单详情
     */
    WageDTO getWageById(String id);

    /**
     * 查询工资单的员工明细列表
     *
     * @param wageId 工资单ID
     * @return 工资明细列表
     */
    List<Map<String, Object>> listWageItemsByWageId(String wageId);

    /**
     * 查询员工的工资明细列表
     *
     * @param employeeId 员工ID
     * @return 工资明细列表
     */
    List<Map<String, Object>> listWageItemsByEmployeeId(String employeeId);

    /**
     * 发布工资单
     *
     * @param id 工资单ID
     * @param publishBy 发布人ID
     * @param publishByName 发布人姓名
     * @return 是否成功
     */
    boolean publishWage(String id, String publishBy, String publishByName);
}
