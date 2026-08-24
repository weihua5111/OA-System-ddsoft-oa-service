package org.flowengine.admin.facade.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.personnel.service.PersonnelService;
import org.flowengine.admin.domain.model.personnel.entity.EmployeePO;
import org.flowengine.admin.facade.AdminPersonnelFacade;
import org.flowengine.admin.facade.dto.EmployeeDTO;
import org.flowengine.admin.facade.dto.EmployeeQueryDTO;
import org.flowengine.common.result.PageResult;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 人员管理门面实现
 * <p>
 * 隔离外部依赖，提供稳定的内部接口
 * 负责参数转换、Service调用、结果转换
 *
 * @author ChenWeihua
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminPersonnelFacadeImpl implements AdminPersonnelFacade {

    private final PersonnelService personnelService;

    @Override
    public PageResult<EmployeeDTO> listEmployees(EmployeeQueryDTO query) {
        Map<String, Object> params = new HashMap<>();
        if (query.getKeyword() != null) {
            params.put("keyword", query.getKeyword());
        }
        if (query.getDepartmentId() != null) {
            params.put("departmentId", query.getDepartmentId());
        }
        if (query.getOnJobStatus() != null) {
            params.put("onJobStatus", query.getOnJobStatus());
        }
        if (query.getUserType() != null) {
            params.put("userType", query.getUserType());
        }

        int pageNo = query.getPageNo() != null ? query.getPageNo() : 1;
        int pageSize = query.getPageSize() != null ? query.getPageSize() : 20;
        int offset = (pageNo - 1) * pageSize;
        params.put("offset", offset);
        params.put("limit", pageSize);

        List<EmployeePO> list = personnelService.listEmployee(params);
        Map<String, Object> stats = personnelService.getEmployeeStats();
        long total = stats.get("total") != null ? ((Number) stats.get("total")).longValue() : 0;

        List<EmployeeDTO> dtoList = list.stream()
                .map(this::convertToDTO)
                .toList();

        return PageResult.of(dtoList, total, pageNo, pageSize);
    }

    @Override
    public EmployeeDTO getEmployeeById(String id) {
        EmployeePO employee = personnelService.getEmployeeById(id);
        return employee != null ? convertToDTO(employee) : null;
    }

    @Override
    public EmployeeDTO getEmployeeByUserId(Long userId) {
        Map<String, Object> params = new HashMap<>();
        params.put("userId", userId);
        List<EmployeePO> list = personnelService.listEmployee(params);
        return list.isEmpty() ? null : convertToDTO(list.getFirst());
    }

    @Override
    public Map<String, Object> getEmployeeStats() {
        return personnelService.getEmployeeStats();
    }

    @Override
    public List<Map<String, Object>> listWorkExperience(String employeeId) {
        return personnelService.listWorkByEmployeeId(employeeId).stream()
                .map(work -> {
                    Map<String, Object> map = new HashMap<>();
                    map.put("id", work.getId());
                    map.put("employeeId", work.getEmployeeId());
                    map.put("companyName", work.getCompanyName());
                    map.put("postName", work.getPostName());
                    map.put("startDate", work.getStartDate());
                    map.put("endDate", work.getEndDate());
                    map.put("description", work.getDescription());
                    return map;
                })
                .toList();
    }

    @Override
    public List<Map<String, Object>> listFamilyMembers(String employeeId) {
        return personnelService.listFamilyByEmployeeId(employeeId).stream()
                .map(family -> {
                    Map<String, Object> map = new HashMap<>();
                    map.put("id", family.getId());
                    map.put("employeeId", family.getEmployeeId());
                    map.put("name", family.getName());
                    map.put("relation", family.getRelation());
                    map.put("phone", family.getPhone());
                    map.put("workUnit", family.getWorkUnit());
                    map.put("description", family.getDescription());
                    return map;
                })
                .toList();
    }

    private EmployeeDTO convertToDTO(EmployeePO po) {
        EmployeeDTO dto = new EmployeeDTO();
        dto.setId(po.getId());
        dto.setUserId(po.getUserId());
        dto.setPersonnelName(po.getPersonnelName());
        dto.setLoginName(po.getLoginName());
        dto.setPhone(po.getPhone());
        dto.setEmail(po.getEmail());
        dto.setGender(po.getGender());
        dto.setNation(po.getNation());
        dto.setBirthday(po.getBirthday());
        dto.setIdCard(po.getIdCard());
        dto.setNativePlace(po.getNativePlace());
        dto.setMaritalStatus(po.getMaritalStatus());
        dto.setPoliticalStatus(po.getPoliticalStatus());
        dto.setEducation(po.getEducation());
        dto.setGraduateSchool(po.getGraduateSchool());
        dto.setMajor(po.getMajor());
        dto.setNo(po.getNo());
        dto.setDepartmentId(po.getDepartmentId());
        dto.setDepartmentName(po.getDepartmentName());
        dto.setPostName(po.getPostName());
        dto.setPostLevel(po.getPostLevel());
        dto.setEntryDate(po.getEntryDate());
        dto.setOnJobStatus(po.getOnJobStatus());
        dto.setUserType(po.getUserType());
        dto.setContractType(po.getContractType());
        dto.setContractStart(po.getContractStart());
        dto.setContractEnd(po.getContractEnd());
        dto.setSalary(po.getSalary());
        dto.setAvatarUrl(po.getAvatarUrl());
        dto.setStatus(po.getStatus());
        dto.setCreateTime(po.getCreateTime());
        return dto;
    }
}
