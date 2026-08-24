package org.flowengine.admin.application.personnel.service;

import org.flowengine.admin.domain.model.personnel.entity.*;
import org.flowengine.admin.web.personnel.dto.*;
import org.flowengine.admin.web.personnel.vo.*;

import java.util.List;
import java.util.Map;

/**
 * 人员管理 Service 接口（增强版）
 *
 * @author 陈伟华
 */
public interface PersonnelService {

    // ==================== 员工档案 ====================

    /**
     * 分页查询员工列表
     */
    EmployeePageVO pageEmployee(EmployeeQueryDTO query);

    /**
     * 员工列表（条件查询）
     */
    List<EmployeePO> listEmployee(Map<String, Object> params);

    /**
     * 获取员工详情（综合）
     */
    EmployeeDetailVO getEmployeeDetail(String id);

    /**
     * 获取员工档案详情
     */
    EmployeePO getEmployeeById(String id);

    /**
     * 保存员工档案（含工作经历、家庭成员）
     */
    boolean saveEmployee(EmployeePO employee, List<EmployeeWorkPO> workList, List<EmployeeFamilyPO> familyList);

    /**
     * 保存员工档案（综合）
     */
    boolean saveEmployeeFull(EmployeeFullDTO dto);

    /**
     * 更新员工档案
     */
    boolean updateEmployee(EmployeePO employee);

    /**
     * 删除员工档案
     */
    boolean deleteEmployee(String id);

    /**
     * 批量删除员工档案
     */
    boolean deleteEmployees(List<String> ids);

    /**
     * 员工统计信息
     */
    Map<String, Object> getEmployeeStats();

    /**
     * 人事统计（首页仪表盘）
     */
    PersonnelStatsVO getPersonnelStats();

    // ==================== 工作经历 ====================

    /**
     * 员工工作经历列表
     */
    List<EmployeeWorkPO> listWorkByEmployeeId(String employeeId);

    /**
     * 保存工作经历
     */
    boolean saveWork(EmployeeWorkPO work);

    /**
     * 删除工作经历
     */
    boolean deleteWork(String id);

    // ==================== 家庭成员 ====================

    /**
     * 员工家庭成员列表
     */
    List<EmployeeFamilyPO> listFamilyByEmployeeId(String employeeId);

    /**
     * 保存家庭成员
     */
    boolean saveFamily(EmployeeFamilyPO family);

    /**
     * 删除家庭成员
     */
    boolean deleteFamily(String id);

    // ==================== 学历信息 ====================

    /**
     * 员工学历列表
     */
    List<EmployeeEducationPO> listEducationByEmployeeId(String employeeId);

    /**
     * 获取学历详情
     */
    EmployeeEducationPO getEducationById(String id);

    /**
     * 保存学历
     */
    boolean saveEducation(EmployeeEducationPO education);

    /**
     * 删除学历
     */
    boolean deleteEducation(String id);

    // ==================== 工资单管理 ====================

    /**
     * 工资单列表
     */
    List<WagePO> listWage(Map<String, Object> params);

    /**
     * 工资单详情
     */
    WagePO getWageById(String id);

    /**
     * 保存工资单
     */
    boolean saveWage(WagePO wage);

    /**
     * 发布工资单
     */
    boolean publishWage(String id, String publishBy, String publishByName);

    /**
     * 删除工资单
     */
    boolean deleteWage(String id);

    /**
     * 工资单统计
     */
    WageStatsVO getWageStats();

    // ==================== 工资明细 ====================

    /**
     * 工资明细列表（按工资单ID）
     */
    List<WageItemPO> listWageItemByWageId(String wageId);

    /**
     * 工资明细列表（按员工ID）
     */
    List<WageItemPO> listWageItemByEmployeeId(String employeeId);

    /**
     * 工资明细详情
     */
    WageItemPO getWageItemById(String id);

    /**
     * 保存工资明细
     */
    boolean saveWageItem(WageItemPO item);

    /**
     * 批量保存工资明细
     */
    boolean saveWageItems(List<WageItemPO> items);

    /**
     * 删除工资明细
     */
    boolean deleteWageItem(String id);

    // ==================== 合同管理 ====================

    /**
     * 合同列表（分页）
     */
    ContractListVO pageContract(ContractQueryDTO query);

    /**
     * 合同列表（条件查询）
     */
    List<PersonnelContractPO> listContract(Map<String, Object> params);

    /**
     * 合同详情
     */
    ContractDetailVO getContractDetail(String id);

    /**
     * 合同详情（基础）
     */
    PersonnelContractPO getContractById(String id);

    /**
     * 保存合同
     */
    boolean saveContract(PersonnelContractPO contract);

    /**
     * 更新合同
     */
    boolean updateContract(PersonnelContractPO contract);

    /**
     * 删除合同
     */
    boolean deleteContract(String id);

    /**
     * 合同签署
     */
    boolean signContract(String id, String signedBy, String signedByName, String signature);

    /**
     * 合同终止
     */
    boolean terminateContract(String id, String terminateReason, String terminatedBy, String terminatedByName);

    /**
     * 合同倒计时计算
     */
    ContractCountdownVO calculateContractCountdown(String endDate);

    /**
     * 员工合同列表
     */
    List<PersonnelContractPO> listContractByEmployeeId(String employeeId);

    /**
     * 合同统计
     */
    ContractStatsVO getContractStats();

    // ==================== 批量导入导出 ====================

    /**
     * 批量导入员工
     */
    ImportResultDTO importEmployees(EmployeeImportDTO importDTO);

    /**
     * 导出员工Excel
     */
    byte[] exportEmployees(EmployeeQueryDTO query);

    /**
     * 获取导入模板
     */
    byte[] getImportTemplate();

    /**
     * 导出工资单Excel
     */
    byte[] exportWage(String wageId);

    /**
     * 获取工资导入模板
     */
    byte[] getWageImportTemplate();
}
