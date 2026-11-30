package org.flowengine.admin.application.personnel.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.personnel.service.PersonnelImportExportService;
import org.flowengine.admin.application.personnel.service.PersonnelService;
import org.flowengine.admin.domain.model.personnel.entity.*;
import org.flowengine.admin.domain.model.personnel.repository.*;
import org.flowengine.admin.web.personnel.dto.*;
import org.flowengine.admin.web.personnel.vo.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 人员管理 Service 实现（增强版）
 *
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PersonnelServiceImpl implements PersonnelService {

    // 重构说明：将MyBatis Mapper依赖替换为Repository接口
    // 通过Repository适配器实现DDD分层架构，解除应用层对基础设施层的直接依赖
    private final EmployeeRepository employeeRepository;
    private final EmployeeWorkRepository employeeWorkRepository;
    private final EmployeeFamilyRepository employeeFamilyRepository;
    private final EmployeeEducationRepository employeeEducationRepository;
    private final PersonnelContractRepository contractRepository;
    private final WageRepository wageRepository;
    private final PersonnelImportExportService personnelImportExportService;

    // ==================== 员工档案 ====================

    @Override
    public EmployeePageVO pageEmployee(EmployeeQueryDTO query) {
        // 使用Repository查询员工分页数据
        List<EmployeePO> list = employeeRepository.selectByQuery(query);
        Long total = employeeRepository.countByQuery(query);
        
        EmployeePageVO pageVO = new EmployeePageVO();
        pageVO.setList(list);
        pageVO.setTotalCount(total);
        pageVO.setPageNum(query.getPageNum());
        pageVO.setPageSize(query.getPageSize());
        pageVO.calculatePageInfo();
        return pageVO;
    }

    @Override
    public List<EmployeePO> listEmployee(Map<String, Object> params) {
        String keyword = params != null ? (String) params.get("keyword") : null;
        Long deptId = params != null && params.get("departmentId") != null
                ? Long.valueOf(params.get("departmentId").toString()) : null;
        String status = params != null ? (String) params.get("onJobStatus") : null;

        // 使用Repository查询员工列表
        List<EmployeePO> list;
        if (keyword != null && !keyword.isBlank()) {
            list = employeeRepository.selectByKeyword(keyword);
        } else if (deptId != null) {
            list = employeeRepository.selectByDeptId(deptId);
        } else {
            list = employeeRepository.selectAll();
        }

        if (status != null && !status.isBlank()) {
            list = list.stream()
                    .filter(e -> status.equals(e.getOnJobStatus()))
                    .collect(Collectors.toList());
        }
        return list;
    }

    @Override
    public EmployeeDetailVO getEmployeeDetail(String id) {
        // 使用Repository查询员工详情
        EmployeePO employee = employeeRepository.findById(id).orElse(null);
        if (employee == null) {
            return null;
        }

        EmployeeDetailVO vo = new EmployeeDetailVO();
        vo.setBaseInfo(employee);
        vo.setUserId(employee.getUserId());
        
        // 使用Repository查询关联信息
        vo.setWorkList(employeeWorkRepository.selectWorkByEmployeeId(id));
        vo.setFamilyList(employeeFamilyRepository.selectFamilyByEmployeeId(id));
        vo.setEducationList(employeeEducationRepository.selectByEmployeeId(id));
        
        return vo;
    }

    @Override
    public EmployeePO getEmployeeById(String id) {
        return employeeRepository.findById(id).orElse(null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveEmployee(EmployeePO employee, List<EmployeeWorkPO> workList, List<EmployeeFamilyPO> familyList) {
        // 使用Repository保存员工主档案
        if (employee.getId() == null || employee.getId().isBlank()) {
            log.info("新增员工档案, name={}", employee.getPersonnelName());
            boolean inserted = employeeRepository.insert(employee);
            if (!inserted) return false;
        } else {
            log.info("更新员工档案, id={}, name={}", employee.getId(), employee.getPersonnelName());
            employeeRepository.updateById(employee);
        }

        String empId = employee.getId();

        // 使用Repository处理工作经历
        if (workList != null && !workList.isEmpty()) {
            employeeWorkRepository.deleteWorkByEmployeeId(empId);
            for (EmployeeWorkPO work : workList) {
                work.setEmployeeId(empId);
                employeeWorkRepository.insert(work);
            }
        }

        // 使用Repository处理家庭成员
        if (familyList != null && !familyList.isEmpty()) {
            employeeFamilyRepository.deleteFamilyByEmployeeId(empId);
            for (EmployeeFamilyPO family : familyList) {
                family.setEmployeeId(empId);
                employeeFamilyRepository.insert(family);
            }
        }

        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveEmployeeFull(EmployeeFullDTO dto) {
        EmployeePO employee = dto.getEmployee();
        if (employee == null) {
            return false;
        }
        
        // 使用Repository保存主档案
        boolean result = saveEmployee(employee, dto.getWorkList(), dto.getFamilyList());
        if (!result) {
            return false;
        }
        
        // 使用Repository处理学历信息
        if (dto.getEmployee().getEducation() != null && !dto.getEmployee().getEducation().isBlank()) {
            EmployeeEducationPO edu = new EmployeeEducationPO();
            edu.setEmployeeId(dto.getEmployee().getId());
            edu.setEducation(dto.getEmployee().getEducation());
            edu.setSchool(dto.getEmployee().getGraduateSchool());
            edu.setMajor(dto.getEmployee().getMajor());
            edu.setIsHighest(true);
            employeeEducationRepository.insert(edu);
        }
        
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateEmployee(EmployeePO employee) {
        if (employee.getId() == null || employee.getId().isBlank()) {
            return false;
        }
        log.info("更新员工档案, id={}, name={}", employee.getId(), employee.getPersonnelName());
        return employeeRepository.updateById(employee);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteEmployee(String id) {
        log.info("删除员工档案, id={}", id);
        return employeeRepository.deleteById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteEmployees(List<String> ids) {
        if (ids == null || ids.isEmpty()) {
            return false;
        }
        log.info("批量删除员工档案, count={}", ids.size());
        for (String id : ids) {
            employeeRepository.deleteById(id);
        }
        return true;
    }

    @Override
    public Map<String, Object> getEmployeeStats() {
        Map<String, Object> stats = new HashMap<>();
        // 使用Repository查询员工统计信息
        stats.put("total", employeeRepository.selectAll().size());
        stats.put("onJob", employeeRepository.countByStatus(EmployeePO.JOB_STATUS_ON_JOB));
        stats.put("leave", employeeRepository.countByStatus(EmployeePO.JOB_STATUS_LEAVE));
        stats.put("intern", employeeRepository.countByStatus(EmployeePO.JOB_STATUS_INTERN));
        stats.put("probation", employeeRepository.countByStatus(EmployeePO.JOB_STATUS_INTERN));
        return stats;
    }

    @Override
    public PersonnelStatsVO getPersonnelStats() {
        PersonnelStatsVO stats = new PersonnelStatsVO();
        
        // 使用Repository查询所有员工
        List<EmployeePO> allEmployees = employeeRepository.selectAll();
        stats.setTotalCount(allEmployees.size());
        
        // 在岗人数
        stats.setOnJobCount((int) allEmployees.stream()
                .filter(e -> EmployeePO.JOB_STATUS_ON_JOB.equals(e.getOnJobStatus()))
                .count());
        
        // 离职人数
        stats.setLeaveCount((int) allEmployees.stream()
                .filter(e -> EmployeePO.JOB_STATUS_LEAVE.equals(e.getOnJobStatus()))
                .count());
        
        // 试用期人数（实习状态视为试用期）
        stats.setTrialCount((int) allEmployees.stream()
                .filter(e -> EmployeePO.JOB_STATUS_INTERN.equals(e.getOnJobStatus()))
                .count());
        
        // 本月入职人数
        LocalDate monthStart = LocalDate.now().withDayOfMonth(1);
        stats.setThisMonthEntryCount((int) allEmployees.stream()
                .filter(e -> e.getEntryDate() != null && !e.getEntryDate().isBefore(monthStart))
                .count());
        
        // 新招人员（本月入职）
        stats.setNewHireCount(stats.getThisMonthEntryCount());
        
        // 合同即将到期人数（30天内）
        LocalDate thirtyDaysLater = LocalDate.now().plusDays(30);
        // 使用Repository查询所有合同
        List<PersonnelContractPO> contracts = contractRepository.selectAll();
        stats.setContractExpiringCount((int) contracts.stream()
                .filter(c -> c.getEndDate() != null 
                        && !c.getEndDate().isBefore(LocalDate.now())
                        && !c.getEndDate().isAfter(thirtyDaysLater)
                        && PersonnelContractPO.STATUS_SIGNED.equals(c.getStatus()))
                .count());
        
        // 简化的人力成本计算（如果有薪资字段）
        BigDecimal totalCost = allEmployees.stream()
                .filter(e -> EmployeePO.JOB_STATUS_ON_JOB.equals(e.getOnJobStatus()))
                .map(e -> e.getSalary() != null ? e.getSalary() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        
        // 转换为万元
        stats.setHrCostMonth(totalCost.divide(BigDecimal.valueOf(10000), 2, java.math.RoundingMode.HALF_UP));
        stats.setHrCostTotal(stats.getHrCostMonth().multiply(BigDecimal.valueOf(12)));
        
        return stats;
    }

    // ==================== 工作经历 ====================

    @Override
    public List<EmployeeWorkPO> listWorkByEmployeeId(String employeeId) {
        return employeeWorkRepository.selectWorkByEmployeeId(employeeId);
    }

    @Override
    public boolean saveWork(EmployeeWorkPO work) {
        if (work.getId() == null || work.getId().isBlank()) {
            return employeeWorkRepository.insert(work);
        } else {
            return employeeWorkRepository.updateById(work);
        }
    }

    @Override
    public boolean deleteWork(String id) {
        return employeeWorkRepository.deleteById(id);
    }

    // ==================== 家庭成员 ====================

    @Override
    public List<EmployeeFamilyPO> listFamilyByEmployeeId(String employeeId) {
        return employeeFamilyRepository.selectFamilyByEmployeeId(employeeId);
    }

    @Override
    public boolean saveFamily(EmployeeFamilyPO family) {
        if (family.getId() == null || family.getId().isBlank()) {
            return employeeFamilyRepository.insert(family);
        } else {
            return employeeFamilyRepository.updateById(family);
        }
    }

    @Override
    public boolean deleteFamily(String id) {
        return employeeFamilyRepository.deleteById(id);
    }

    // ==================== 学历信息 ====================

    @Override
    public List<EmployeeEducationPO> listEducationByEmployeeId(String employeeId) {
        return employeeEducationRepository.selectByEmployeeId(employeeId);
    }

    @Override
    public EmployeeEducationPO getEducationById(String id) {
        return employeeEducationRepository.findById(id).orElse(null);
    }

    @Override
    public boolean saveEducation(EmployeeEducationPO education) {
        if (education.getId() == null || education.getId().isBlank()) {
            return employeeEducationRepository.insert(education);
        } else {
            return employeeEducationRepository.updateById(education);
        }
    }

    @Override
    public boolean deleteEducation(String id) {
        return employeeEducationRepository.deleteById(id);
    }

    // ==================== 工资单管理 ====================

    @Override
    public List<WagePO> listWage(Map<String, Object> params) {
        String status = params != null ? (String) params.get("status") : null;
        if (status != null && !status.isBlank()) {
            return wageRepository.selectByStatus(status);
        }
        return wageRepository.selectAll();
    }

    @Override
    public WagePO getWageById(String id) {
        return wageRepository.findById(id).orElse(null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveWage(WagePO wage) {
        if (wage.getId() == null || wage.getId().isBlank()) {
            wage.setWageNo(generateWageNo());
            wage.setStatus(WagePO.STATUS_DRAFT);
            log.info("新增工资单, title={}", wage.getTitle());
            return wageRepository.insert(wage);
        } else {
            log.info("更新工资单, id={}, title={}", wage.getId(), wage.getTitle());
            return wageRepository.updateById(wage);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean publishWage(String id, String publishBy, String publishByName) {
        // 使用Repository查询工资单
        WagePO wage = wageRepository.findById(id).orElse(null);
        if (wage == null) return false;

        // 使用Repository查询工资明细
        List<WageItemPO> items = wageRepository.selectItemsByWageId(id);
        BigDecimal total = items.stream()
                .map(WageItemPO::getRealPay)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        wage.setStatus(WagePO.STATUS_PUBLISHED);
        wage.setPublishTime(LocalDateTime.now());
        wage.setPublishBy(publishBy);
        wage.setPublishByName(publishByName);
        wage.setTotalAmount(total);
        wage.setTotalCount(items.size());

        log.info("发布工资单, id={}, totalCount={}, totalAmount={}", id, items.size(), total);
        return wageRepository.updateById(wage);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteWage(String id) {
        log.info("删除工资单, id={}", id);
        wageRepository.deleteItemsByWageId(id);
        return wageRepository.deleteById(id);
    }

    @Override
    public WageStatsVO getWageStats() {
        WageStatsVO stats = new WageStatsVO();
        // 使用Repository查询所有工资单
        List<WagePO> allWages = wageRepository.selectAll();
        
        stats.setTotalCount(allWages.size());
        stats.setPublishedCount((int) allWages.stream()
                .filter(w -> WagePO.STATUS_PUBLISHED.equals(w.getStatus()))
                .count());
        stats.setDraftCount((int) allWages.stream()
                .filter(w -> WagePO.STATUS_DRAFT.equals(w.getStatus()))
                .count());
        
        BigDecimal totalAmount = allWages.stream()
                .map(WagePO::getTotalAmount)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        stats.setTotalAmount(totalAmount);
        
        return stats;
    }

    // ==================== 工资明细 ====================

    @Override
    public List<WageItemPO> listWageItemByWageId(String wageId) {
        return wageRepository.selectItemsByWageId(wageId);
    }

    @Override
    public List<WageItemPO> listWageItemByEmployeeId(String employeeId) {
        return wageRepository.selectItemsByEmployeeId(employeeId);
    }

    @Override
    public WageItemPO getWageItemById(String id) {
        return wageRepository.selectItemById(id).orElse(null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveWageItem(WageItemPO item) {
        calculateWageItem(item);
        if (item.getId() == null || item.getId().isBlank()) {
            return wageRepository.insertItem(item);
        } else {
            return wageRepository.updateItemById(item);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveWageItems(List<WageItemPO> items) {
        if (items == null || items.isEmpty()) return false;
        for (WageItemPO item : items) {
            calculateWageItem(item);
            if (item.getId() == null || item.getId().isBlank()) {
                wageRepository.insertItem(item);
            } else {
                wageRepository.updateItemById(item);
            }
        }
        return true;
    }

    @Override
    public boolean deleteWageItem(String id) {
        return wageRepository.deleteById(id);
    }

    // ==================== 合同管理 ====================

    @Override
    public ContractListVO pageContract(ContractQueryDTO query) {
        // 使用Repository查询合同分页数据
        List<PersonnelContractPO> list = contractRepository.selectByQuery(query);
        Long total = contractRepository.countByQuery(query);
        
        ContractListVO vo = new ContractListVO();
        vo.setContractList(list);
        vo.setTotalCount(total);
        vo.setPageNum(query.getPageNum());
        vo.setPageSize(query.getPageSize());
        vo.calculatePageInfo();
        return vo;
    }

    @Override
    public List<PersonnelContractPO> listContract(Map<String, Object> params) {
        String keyword = params != null ? (String) params.get("keyword") : null;
        Long deptId = params != null && params.get("departmentId") != null
                ? Long.valueOf(params.get("departmentId").toString()) : null;
        String status = params != null ? (String) params.get("status") : null;

        // 使用Repository查询合同列表
        List<PersonnelContractPO> list;
        if (keyword != null && !keyword.isBlank()) {
            list = contractRepository.selectByKeyword(keyword);
        } else if (deptId != null) {
            list = contractRepository.selectByDepartmentId(deptId);
        } else if (status != null && !status.isBlank()) {
            list = contractRepository.selectByStatus(status);
        } else {
            list = contractRepository.selectAll();
        }
        return list;
    }

    @Override
    public ContractDetailVO getContractDetail(String id) {
        // 使用Repository查询合同详情
        PersonnelContractPO contract = contractRepository.findById(id).orElse(null);
        if (contract == null) {
            return null;
        }

        ContractDetailVO vo = new ContractDetailVO();
        
        // 基本信息
        ContractDetailVO.ContractBaseInfo baseInfo = new ContractDetailVO.ContractBaseInfo();
        baseInfo.setId(contract.getId());
        baseInfo.setContractNo(contract.getContractNo());
        baseInfo.setContractName(contract.getContractName());
        baseInfo.setContractType(contract.getContractType());
        baseInfo.setStartDate(contract.getStartDate() != null ? contract.getStartDate().toString() : null);
        baseInfo.setEndDate(contract.getEndDate() != null ? contract.getEndDate().toString() : null);
        baseInfo.setContractYears(contract.getContractYears());
        baseInfo.setProbationMonths(contract.getProbationMonths());
        baseInfo.setProbationSalary(contract.getProbationSalary());
        baseInfo.setFormalSalary(contract.getFormalSalary());
        baseInfo.setContractAmount(contract.getContractAmount());
        baseInfo.setStatus(contract.getStatus());
        baseInfo.setSignTime(contract.getSignTime() != null ? contract.getSignTime().toString() : null);
        baseInfo.setSignByName(contract.getSignByName());
        baseInfo.setTerminateDate(contract.getTerminateDate() != null ? contract.getTerminateDate().toString() : null);
        baseInfo.setTerminateReason(contract.getTerminateReason());
        baseInfo.setTerminateByName(contract.getTerminateByName());
        baseInfo.setAttachmentUrl(contract.getAttachmentUrl());
        baseInfo.setAttachmentName(contract.getAttachmentName());
        vo.setBaseInfo(baseInfo);
        
        // 倒计时信息
        ContractCountdownVO countdown = calculateContractCountdown(
                contract.getEndDate() != null ? contract.getEndDate().toString() : null);
        ContractDetailVO.ContractCountdown countdownInfo = new ContractDetailVO.ContractCountdown();
        countdownInfo.setDaysRemaining(countdown.getDaysRemaining());
        countdownInfo.setHoursRemaining(countdown.getHoursRemaining());
        countdownInfo.setIsExpired(countdown.getIsExpired());
        countdownInfo.setIsWarning(countdown.getIsWarning());
        countdownInfo.setWarningDays(countdown.getWarningDays());
        vo.setCountdown(countdownInfo);
        
        // 员工信息
        ContractDetailVO.EmployeeBaseInfo employeeInfo = new ContractDetailVO.EmployeeBaseInfo();
        employeeInfo.setEmployeeId(contract.getEmployeeId());
        employeeInfo.setEmployeeName(contract.getEmployeeName());
        employeeInfo.setEmployeeNo(contract.getEmployeeNo());
        employeeInfo.setDepartmentName(contract.getDepartmentName());
        employeeInfo.setPhone(contract.getPhone());
        vo.setEmployeeInfo(employeeInfo);
        
        return vo;
    }

    @Override
    public PersonnelContractPO getContractById(String id) {
        return contractRepository.findById(id).orElse(null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveContract(PersonnelContractPO contract) {
        if (contract.getId() == null || contract.getId().isBlank()) {
            contract.setContractNo(generateContractNo());
            contract.setStatus(PersonnelContractPO.STATUS_DRAFT);
            log.info("新增合同, name={}, employeeName={}", contract.getContractName(), contract.getEmployeeName());
            return contractRepository.insert(contract);
        } else {
            log.info("更新合同, id={}, name={}", contract.getId(), contract.getContractName());
            return contractRepository.updateById(contract);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateContract(PersonnelContractPO contract) {
        if (contract.getId() == null || contract.getId().isBlank()) {
            return false;
        }
        log.info("更新合同, id={}, name={}", contract.getId(), contract.getContractName());
        return contractRepository.updateById(contract);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteContract(String id) {
        log.info("删除合同, id={}", id);
        return contractRepository.deleteById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean signContract(String id, String signedBy, String signedByName, String signature) {
        // 使用Repository查询合同
        PersonnelContractPO contract = contractRepository.findById(id).orElse(null);
        if (contract == null) return false;

        contract.setStatus(PersonnelContractPO.STATUS_SIGNED);
        contract.setSignTime(LocalDateTime.now());
        contract.setSignBy(signedBy);
        contract.setSignByName(signedByName);

        log.info("签署合同, id={}, signedBy={}", id, signedByName);
        return contractRepository.updateById(contract);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean terminateContract(String id, String terminateReason, String terminatedBy, String terminatedByName) {
        // 使用Repository查询合同
        PersonnelContractPO contract = contractRepository.findById(id).orElse(null);
        if (contract == null) return false;

        contract.setStatus(PersonnelContractPO.STATUS_TERMINATED);
        contract.setTerminateDate(LocalDate.now());
        contract.setTerminateReason(terminateReason);
        contract.setTerminateBy(terminatedBy);
        contract.setTerminateByName(terminatedByName);

        log.info("终止合同, id={}, reason={}", id, terminateReason);
        return contractRepository.updateById(contract);
    }

    @Override
    public ContractCountdownVO calculateContractCountdown(String endDateStr) {
        ContractCountdownVO vo = new ContractCountdownVO();
        if (endDateStr == null || endDateStr.isBlank()) {
            vo.setIsExpired(true);
            vo.setIsWarning(false);
            vo.setDaysRemaining(0);
            vo.setCountdownText("无合同到期日期");
            return vo;
        }
        
        LocalDate endDate = LocalDate.parse(endDateStr);
        vo.calculateFromEndDate(endDate);
        return vo;
    }

    @Override
    public List<PersonnelContractPO> listContractByEmployeeId(String employeeId) {
        return contractRepository.selectByEmployeeId(employeeId);
    }

    @Override
    public ContractStatsVO getContractStats() {
        ContractStatsVO stats = new ContractStatsVO();
        // 使用Repository查询所有合同
        List<PersonnelContractPO> allContracts = contractRepository.selectAll();
        
        stats.setTotalCount(allContracts.size());
        
        // 按类型统计
        stats.setFormalCount((int) allContracts.stream()
                .filter(c -> PersonnelContractPO.TYPE_FIXED.equals(c.getContractType())).count());
        stats.setTempCount((int) allContracts.stream()
                .filter(c -> PersonnelContractPO.TYPE_UNLIMITED.equals(c.getContractType())).count());
        stats.setInternCount((int) allContracts.stream()
                .filter(c -> PersonnelContractPO.TYPE_PROJECT.equals(c.getContractType())).count());
        
        // 按状态统计
        stats.setPendingSignCount((int) allContracts.stream()
                .filter(c -> PersonnelContractPO.STATUS_PENDING.equals(c.getStatus())).count());
        stats.setExecutingCount((int) allContracts.stream()
                .filter(c -> PersonnelContractPO.STATUS_EXECUTING.equals(c.getStatus())).count());
        stats.setTerminatedCount((int) allContracts.stream()
                .filter(c -> PersonnelContractPO.STATUS_TERMINATED.equals(c.getStatus())).count());
        
        // 即将到期（30天内）
        LocalDate thirtyDaysLater = LocalDate.now().plusDays(30);
        stats.setExpiringCount((int) allContracts.stream()
                .filter(c -> c.getEndDate() != null 
                        && !c.getEndDate().isBefore(LocalDate.now())
                        && !c.getEndDate().isAfter(thirtyDaysLater)
                        && PersonnelContractPO.STATUS_SIGNED.equals(c.getStatus()))
                .count());
        
        // 已过期
        stats.setExpiredCount((int) allContracts.stream()
                .filter(c -> c.getEndDate() != null 
                        && c.getEndDate().isBefore(LocalDate.now())
                        && PersonnelContractPO.STATUS_SIGNED.equals(c.getStatus()))
                .count());
        
        // 本月到期
        LocalDate monthEnd = LocalDate.now().withDayOfMonth(LocalDate.now().lengthOfMonth());
        stats.setThisMonthExpiringCount((int) allContracts.stream()
                .filter(c -> c.getEndDate() != null 
                        && !c.getEndDate().isBefore(LocalDate.now())
                        && !c.getEndDate().isAfter(monthEnd))
                .count());
        
        return stats;
    }

    // ==================== 批量导入导出 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ImportResultDTO importEmployees(EmployeeImportDTO importDTO) {
        ImportResultDTO result = new ImportResultDTO();
        
        if (importDTO.getItems() == null || importDTO.getItems().isEmpty()) {
            result.setMessage("导入数据为空");
            return result;
        }
        
        result.setTotalCount(importDTO.getItems().size());
        
        for (int i = 0; i < importDTO.getItems().size(); i++) {
            EmployeeImportDTO.EmployeeImportItem item = importDTO.getItems().get(i);
            int rowNum = i + 2; // Excel行号从2开始（1是表头）
            
            try {
                // 验证必填字段
                if (item.getPersonnelName() == null || item.getPersonnelName().isBlank()) {
                    result.addError(rowNum, "personnelName", "姓名为必填字段");
                    continue;
                }
                
                // 创建员工实体
                EmployeePO employee = new EmployeePO();
                employee.setPersonnelName(item.getPersonnelName());
                employee.setLoginName(item.getLoginName());
                employee.setNo(item.getNo());
                employee.setGender(item.getGender());
                employee.setPhone(item.getPhone());
                employee.setEmail(item.getEmail());
                employee.setIdCard(item.getIdCard());
                employee.setNation(item.getNation());
                employee.setNativePlace(item.getNativePlace());
                employee.setMaritalStatus(item.getMaritalStatus());
                employee.setDepartmentName(item.getDepartmentName());
                employee.setPostName(item.getPostName());
                employee.setEntryDate(item.getEntryDate() != null ? LocalDate.parse(item.getEntryDate()) : null);
                employee.setOnJobStatus(item.getOnJobStatus() != null ? item.getOnJobStatus() : EmployeePO.JOB_STATUS_ON_JOB);
                employee.setContractType(item.getContractType());
                employee.setContractStart(item.getContractStart() != null ? LocalDate.parse(item.getContractStart()) : null);
                employee.setContractEnd(item.getContractEnd() != null ? LocalDate.parse(item.getContractEnd()) : null);
                employee.setSalary(item.getSalary());
                employee.setEducation(item.getEducation());
                employee.setGraduateSchool(item.getGraduateSchool());
                employee.setMajor(item.getMajor());
                
                // 使用Repository保存员工
                boolean success = employeeRepository.insert(employee);
                if (success) {
                    result.incrementSuccess();
                } else {
                    result.addError(rowNum, "system", "保存失败");
                }
            } catch (Exception e) {
                log.error("导入员工异常, row={}, error={}", rowNum, e.getMessage());
                result.addError(rowNum, "system", "导入异常: " + e.getMessage());
            }
        }
        
        result.setMessage(result.getSummaryMessage());
        return result;
    }

    @Override
    public byte[] exportEmployees(EmployeeQueryDTO query) {
        // 从数据库查询员工数据并委托 PersonnelImportExportService 导出，
        // 避免在应用中存在两套导出的重复实现
        List<EmployeePO> employees = employeeRepository.selectByQuery(query);
        EmployeeImportDTO.EmployeeImportItem[] items = employees.stream()
                .map(this::toImportItem)
                .toArray(EmployeeImportDTO.EmployeeImportItem[]::new);
        return personnelImportExportService.exportEmployeeExcel(items);
    }

    @Override
    public byte[] getImportTemplate() {
        return personnelImportExportService.generateImportTemplate();
    }

    @Override
    public byte[] exportWage(String wageId) {
        return personnelImportExportService.exportWageExcel(wageId);
    }

    @Override
    public byte[] getWageImportTemplate() {
        return personnelImportExportService.generateWageImportTemplate();
    }

    // ==================== 私有方法 ====================

    /**
     * 将员工实体转换为导入导出用的数据传输项
     *
     * @param employee 员工实体
     * @return 导入导出项
     */
    private EmployeeImportDTO.EmployeeImportItem toImportItem(EmployeePO employee) {
        EmployeeImportDTO.EmployeeImportItem item = new EmployeeImportDTO.EmployeeImportItem();
        item.setPersonnelName(employee.getPersonnelName());
        item.setLoginName(employee.getLoginName());
        item.setNo(employee.getNo());
        item.setGender(employee.getGender());
        item.setPhone(employee.getPhone());
        item.setEmail(employee.getEmail());
        item.setIdCard(employee.getIdCard());
        item.setBirthday(employee.getBirthday() != null ? employee.getBirthday().format(DateTimeFormatter.ISO_LOCAL_DATE) : null);
        item.setNation(employee.getNation());
        item.setNativePlace(employee.getNativePlace());
        item.setMaritalStatus(employee.getMaritalStatus());
        item.setDepartmentName(employee.getDepartmentName());
        item.setPostName(employee.getPostName());
        item.setEntryDate(employee.getEntryDate() != null ? employee.getEntryDate().format(DateTimeFormatter.ISO_LOCAL_DATE) : null);
        item.setOnJobStatus(employee.getOnJobStatus());
        item.setContractType(employee.getContractType());
        item.setContractStart(employee.getContractStart() != null ? employee.getContractStart().format(DateTimeFormatter.ISO_LOCAL_DATE) : null);
        item.setContractEnd(employee.getContractEnd() != null ? employee.getContractEnd().format(DateTimeFormatter.ISO_LOCAL_DATE) : null);
        item.setSalary(employee.getSalary());
        item.setEducation(employee.getEducation());
        item.setGraduateSchool(employee.getGraduateSchool());
        item.setMajor(employee.getMajor());
        return item;
    }

    /**
     * 生成工资单编号
     *
     * @return 工资单编号
     */
    private String generateWageNo() {
        return "WAGE" + System.currentTimeMillis();
    }

    /**
     * 生成合同编号
     *
     * @return 合同编号
     */
    private String generateContractNo() {
        // 使用Repository查询最大合同编号
        String maxNo = contractRepository.selectMaxContractNo();
        if (maxNo == null || maxNo.isBlank()) {
            return "CONT" + LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMM")) + "0001";
        }
        String numPart = maxNo.replaceAll("[^0-9]", "");
        long nextNum = Long.parseLong(numPart) + 1;
        return "CONT" + String.format("%013d", nextNum);
    }

    /**
     * 计算工资明细
     *
     * @param item 工资明细项
     */
    private void calculateWageItem(WageItemPO item) {
        BigDecimal earnings = BigDecimal.ZERO;
        earnings = earnings.add(nvl(item.getBasePay()));
        earnings = earnings.add(nvl(item.getMeritPay()));
        earnings = earnings.add(nvl(item.getBonus()));
        earnings = earnings.add(nvl(item.getOvertimePay()));
        earnings = earnings.add(nvl(item.getMealAllowance()));
        earnings = earnings.add(nvl(item.getTrafficAllowance()));
        earnings = earnings.add(nvl(item.getCommunicationAllowance()));
        earnings = earnings.add(nvl(item.getPositionAllowance()));
        earnings = earnings.add(nvl(item.getFullAttendanceAllowance()));
        earnings = earnings.add(nvl(item.getOtherAllowance()));

        BigDecimal deductions = BigDecimal.ZERO;
        deductions = deductions.add(nvl(item.getLateDeduction()));
        deductions = deductions.add(nvl(item.getAbsenceDeduction()));
        deductions = deductions.add(nvl(item.getPunishment()));
        deductions = deductions.add(nvl(item.getAbsenceDeduct()));
        deductions = deductions.add(nvl(item.getSocialSecurity()));
        deductions = deductions.add(nvl(item.getProvidentFund()));
        deductions = deductions.add(nvl(item.getIndividualTax()));
        deductions = deductions.add(nvl(item.getOtherDeduction()));

        item.setNetPay(earnings);
        item.setRealPay(earnings.subtract(deductions));
    }

    /**
     * 非空值处理
     *
     * @param val BigDecimal值
     * @return 非空的BigDecimal值
     */
    private BigDecimal nvl(BigDecimal val) {
        return val != null ? val : BigDecimal.ZERO;
    }
}
