package org.flowengine.admin.facade.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.personnel.service.PersonnelService;
import org.flowengine.admin.domain.model.personnel.entity.WagePO;
import org.flowengine.admin.facade.AdminSalaryFacade;
import org.flowengine.admin.facade.dto.WageDTO;
import org.flowengine.admin.facade.dto.WageQueryDTO;
import org.flowengine.common.result.PageResult;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 工资管理门面实现
 * <p>
 * 隔离外部依赖，提供稳定的内部接口
 * 负责参数转换、Service调用、结果转换
 *
 * @author ChenWeihua
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminSalaryFacadeImpl implements AdminSalaryFacade {

    private final PersonnelService personnelService;

    @Override
    public PageResult<WageDTO> listWages(WageQueryDTO query) {
        Map<String, Object> params = new HashMap<>();
        if (query.getKeyword() != null) {
            params.put("keyword", query.getKeyword());
        }
        if (query.getWageMonth() != null) {
            params.put("wageMonth", query.getWageMonth());
        }
        if (query.getStatus() != null) {
            params.put("status", query.getStatus());
        }

        int pageNo = query.getPageNo() != null ? query.getPageNo() : 1;
        int pageSize = query.getPageSize() != null ? query.getPageSize() : 20;
        int offset = (pageNo - 1) * pageSize;
        params.put("offset", offset);
        params.put("limit", pageSize);

        List<WagePO> list = personnelService.listWage(params);

        List<WageDTO> dtoList = list.stream()
                .map(this::convertToDTO)
                .toList();

        long total = list.size();
        return PageResult.of(dtoList, total, pageNo, pageSize);
    }

    @Override
    public WageDTO getWageById(String id) {
        WagePO wage = personnelService.getWageById(id);
        return wage != null ? convertToDTO(wage) : null;
    }

    @Override
    public List<Map<String, Object>> listWageItemsByWageId(String wageId) {
        return personnelService.listWageItemByWageId(wageId).stream()
                .map(this::convertWageItemToMap)
                .toList();
    }

    @Override
    public List<Map<String, Object>> listWageItemsByEmployeeId(String employeeId) {
        return personnelService.listWageItemByEmployeeId(employeeId).stream()
                .map(this::convertWageItemToMap)
                .toList();
    }

    @Override
    public boolean publishWage(String id, String publishBy, String publishByName) {
        return personnelService.publishWage(id, publishBy, publishByName);
    }

    private WageDTO convertToDTO(WagePO po) {
        WageDTO dto = new WageDTO();
        dto.setId(po.getId());
        dto.setWageNo(po.getWageNo());
        dto.setTitle(po.getTitle());
        dto.setWageMonth(po.getWageMonth());
        dto.setTotalCount(po.getTotalCount());
        dto.setTotalAmount(po.getTotalAmount());
        dto.setStatus(po.getStatus());
        dto.setPublishTime(po.getPublishTime());
        dto.setPublishBy(po.getPublishBy());
        dto.setPublishByName(po.getPublishByName());
        dto.setDescription(po.getDescription());
        dto.setAttachments(po.getAttachments());
        dto.setCreateTime(po.getCreateTime());
        dto.setUpdateTime(po.getUpdateTime());
        return dto;
    }

    private Map<String, Object> convertWageItemToMap(Object item) {
        Map<String, Object> map = new HashMap<>();
        if (item instanceof org.flowengine.admin.domain.model.personnel.entity.WageItemPO wageItem) {
            map.put("id", wageItem.getId());
            map.put("wageId", wageItem.getWageId());
            map.put("employeeId", wageItem.getEmployeeId());
            map.put("employeeName", wageItem.getEmployeeName());
            map.put("departmentName", wageItem.getDepartmentName());
            map.put("baseSalary", wageItem.getBaseSalary());
            map.put("postSalary", wageItem.getPostSalary());
            map.put("bonus", wageItem.getBonus());
            map.put("allowance", wageItem.getAllowance());
            map.put(" overtimePay", wageItem.getOvertimePay());
            map.put("deduction", wageItem.getDeduction());
            map.put("tax", wageItem.getTax());
            map.put("socialSecurity", wageItem.getSocialSecurity());
            map.put("housingFund", wageItem.getHousingFund());
            map.put("netSalary", wageItem.getNetSalary());
            map.put("remark", wageItem.getOtherDeduction());
            map.put("createTime", wageItem.getCreateTime());
        }
        return map;
    }
}
