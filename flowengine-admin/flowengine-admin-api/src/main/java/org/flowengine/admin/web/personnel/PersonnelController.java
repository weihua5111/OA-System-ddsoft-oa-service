package org.flowengine.admin.web.personnel;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.admin.application.personnel.service.PersonnelService;
import org.flowengine.admin.domain.model.personnel.entity.*;
import org.flowengine.admin.web.personnel.dto.*;
import org.flowengine.admin.web.personnel.vo.*;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

/**
 * 人员管理 Controller（增强版）
 * 涵盖：员工档案、工资管理、合同管理、人事统计
 *
 * @author 陈伟华
 */
@Slf4j
@Validated
@RestController("fePersonnelController")
@RequestMapping("/fe/personnel")
@RequiredArgsConstructor
@Tag(name = "人员管理", description = "员工档案/工资管理/合同管理接口")
public class PersonnelController {

    private final PersonnelService personnelService;

    // ==================== 员工档案 ====================

    @Operation(summary = "员工档案列表（分页）", description = "分页/条件查询员工档案")
    @SaCheckPermission("personnel:employee:list")
    @PostMapping("/employee/page")
    public R<EmployeePageVO> pageEmployee(@Validated @RequestBody EmployeeQueryDTO query) {
        return R.ok(personnelService.pageEmployee(query));
    }

    @Operation(summary = "员工档案列表", description = "条件查询员工档案")
    @SaCheckPermission("personnel:employee:list")
    @PostMapping("/employee/list")
    public R<List<EmployeePO>> listEmployee(@RequestBody Map<String, Object> params) {
        return R.ok(personnelService.listEmployee(params));
    }

    @Operation(summary = "员工档案详情")
    @SaCheckPermission("personnel:employee:query")
    @GetMapping("/employee/{id}")
    public R<EmployeePO> getEmployee(@PathVariable String id) {
        return R.ok(personnelService.getEmployeeById(id));
    }

    @Operation(summary = "员工综合档案详情")
    @SaCheckPermission("personnel:employee:query")
    @GetMapping("/employee/detail/{id}")
    public R<EmployeeDetailVO> getEmployeeDetail(@PathVariable String id) {
        return R.ok(personnelService.getEmployeeDetail(id));
    }

    @Operation(summary = "保存员工档案（含工作经历、家庭成员）")
    @SaCheckPermission("personnel:employee:add")
    @PostMapping("/employee")
    public R<Void> saveEmployee(@Validated @RequestBody EmployeeDTO dto) {
        EmployeePO employee = dto.getEmployee();
        boolean ok = personnelService.saveEmployee(employee, dto.getWorkList(), dto.getFamilyList());
        return ok ? R.ok() : R.fail("保存失败");
    }

    @Operation(summary = "保存员工档案（综合）")
    @SaCheckPermission("personnel:employee:add")
    @PostMapping("/employee/full")
    public R<Void> saveEmployeeFull(@Validated @RequestBody EmployeeFullDTO dto) {
        boolean ok = personnelService.saveEmployeeFull(dto);
        return ok ? R.ok() : R.fail("保存失败");
    }

    @Operation(summary = "更新员工档案")
    @SaCheckPermission("personnel:employee:edit")
    @PutMapping("/employee/{id}")
    public R<Void> updateEmployee(@PathVariable String id, @Validated @RequestBody EmployeePO employee) {
        employee.setId(id);
        boolean ok = personnelService.updateEmployee(employee);
        return ok ? R.ok() : R.fail("更新失败");
    }

    @Operation(summary = "删除员工档案")
    @SaCheckPermission("personnel:employee:remove")
    @DeleteMapping("/employee/{id}")
    public R<Void> deleteEmployee(@PathVariable String id) {
        boolean ok = personnelService.deleteEmployee(id);
        return ok ? R.ok() : R.fail("删除失败");
    }

    @Operation(summary = "批量删除员工档案")
    @SaCheckPermission("personnel:employee:remove")
    @DeleteMapping("/employee/batch")
    public R<Void> deleteEmployees(@RequestBody List<String> ids) {
        boolean ok = personnelService.deleteEmployees(ids);
        return ok ? R.ok() : R.fail("删除失败");
    }

    @Operation(summary = "员工统计信息")
    @SaCheckPermission("personnel:employee:query")
    @GetMapping("/employee/stats")
    public R<Map<String, Object>> getEmployeeStats() {
        return R.ok(personnelService.getEmployeeStats());
    }

    // ==================== 工作经历 ====================

    @Operation(summary = "员工工作经历列表")
    @SaCheckPermission("personnel:employee:query")
    @GetMapping("/employee/{id}/work")
    public R<List<EmployeeWorkPO>> listWork(@PathVariable String id) {
        return R.ok(personnelService.listWorkByEmployeeId(id));
    }

    @Operation(summary = "保存工作经历")
    @SaCheckPermission("personnel:employee:edit")
    @PostMapping("/employee/work")
    public R<Void> saveWork(@Validated @RequestBody EmployeeWorkPO work) {
        boolean ok = personnelService.saveWork(work);
        return ok ? R.ok() : R.fail("保存失败");
    }

    @Operation(summary = "删除工作经历")
    @SaCheckPermission("personnel:employee:remove")
    @DeleteMapping("/employee/work/{id}")
    public R<Void> deleteWork(@PathVariable String id) {
        boolean ok = personnelService.deleteWork(id);
        return ok ? R.ok() : R.fail("删除失败");
    }

    // ==================== 家庭成员 ====================

    @Operation(summary = "员工家庭成员列表")
    @SaCheckPermission("personnel:employee:query")
    @GetMapping("/employee/{id}/family")
    public R<List<EmployeeFamilyPO>> listFamily(@PathVariable String id) {
        return R.ok(personnelService.listFamilyByEmployeeId(id));
    }

    @Operation(summary = "保存家庭成员")
    @SaCheckPermission("personnel:employee:edit")
    @PostMapping("/employee/family")
    public R<Void> saveFamily(@Validated @RequestBody EmployeeFamilyPO family) {
        boolean ok = personnelService.saveFamily(family);
        return ok ? R.ok() : R.fail("保存失败");
    }

    @Operation(summary = "删除家庭成员")
    @SaCheckPermission("personnel:employee:remove")
    @DeleteMapping("/employee/family/{id}")
    public R<Void> deleteFamily(@PathVariable String id) {
        boolean ok = personnelService.deleteFamily(id);
        return ok ? R.ok() : R.fail("删除失败");
    }

    // ==================== 学历信息 ====================

    @Operation(summary = "员工学历列表")
    @SaCheckPermission("personnel:employee:query")
    @GetMapping("/employee/{id}/education")
    public R<List<EmployeeEducationPO>> listEducation(@PathVariable String id) {
        return R.ok(personnelService.listEducationByEmployeeId(id));
    }

    @Operation(summary = "学历详情")
    @SaCheckPermission("personnel:employee:query")
    @GetMapping("/employee/education/{id}")
    public R<EmployeeEducationPO> getEducation(@PathVariable String id) {
        return R.ok(personnelService.getEducationById(id));
    }

    @Operation(summary = "保存学历")
    @SaCheckPermission("personnel:employee:edit")
    @PostMapping("/employee/education")
    public R<Void> saveEducation(@Validated @RequestBody EmployeeEducationPO education) {
        boolean ok = personnelService.saveEducation(education);
        return ok ? R.ok() : R.fail("保存失败");
    }

    @Operation(summary = "删除学历")
    @SaCheckPermission("personnel:employee:remove")
    @DeleteMapping("/employee/education/{id}")
    public R<Void> deleteEducation(@PathVariable String id) {
        boolean ok = personnelService.deleteEducation(id);
        return ok ? R.ok() : R.fail("删除失败");
    }

    // ==================== 工资单管理 ====================

    @Operation(summary = "工资单列表")
    @SaCheckPermission("personnel:wage:list")
    @PostMapping("/wage/list")
    public R<List<WagePO>> listWage(@RequestBody Map<String, Object> params) {
        return R.ok(personnelService.listWage(params));
    }

    @Operation(summary = "工资单详情")
    @SaCheckPermission("personnel:wage:query")
    @GetMapping("/wage/{id}")
    public R<WagePO> getWage(@PathVariable String id) {
        return R.ok(personnelService.getWageById(id));
    }

    @Operation(summary = "保存工资单")
    @SaCheckPermission("personnel:wage:add")
    @PostMapping("/wage")
    public R<Void> saveWage(@Validated @RequestBody WageDTO dto) {
        boolean ok = personnelService.saveWage(dto.getWage());
        return ok ? R.ok() : R.fail("保存失败");
    }

    @Operation(summary = "发布薪资单")
    @SaCheckPermission("personnel:wage:publish")
    @PutMapping("/wage/{id}/publish")
    public R<Void> publishWage(@PathVariable String id) {
        // 20261029-S-7安全加固：发布人身份不再采信客户端自报的 user_id/user_name 请求头。
        // 为什么：这两个 @RequestHeader(required=false) 参数可被任意登录用户伪造，
        // 而端点本身已有 @SaCheckPermission 保证「已登录且具备发布权限」，
        // 身份完全可以取自登录态——原写法等于让薪资发布记录的操作人可被写成任何人名，
        // 审计不可信。登录后 LoginHelper 恒有值，"unknown"/"未知用户" 回退分支一并消除。
        String publishBy = LoginHelper.getUserIdStr();
        String publishByName = LoginHelper.getNickName() != null
                ? LoginHelper.getNickName() : LoginHelper.getUsername();
        boolean ok = personnelService.publishWage(id, publishBy, publishByName);
        return ok ? R.ok() : R.fail("发布失败");
    }

    @Operation(summary = "删除工资单")
    @SaCheckPermission("personnel:wage:remove")
    @DeleteMapping("/wage/{id}")
    public R<Void> deleteWage(@PathVariable String id) {
        boolean ok = personnelService.deleteWage(id);
        return ok ? R.ok() : R.fail("删除失败");
    }

    @Operation(summary = "工资单统计")
    @SaCheckPermission("personnel:wage:query")
    @GetMapping("/wage/stats")
    public R<WageStatsVO> getWageStats() {
        return R.ok(personnelService.getWageStats());
    }

    // ==================== 工资明细 ====================

    @Operation(summary = "工资明细列表（按工资单ID）")
    @SaCheckPermission("personnel:wage:query")
    @GetMapping("/wage/{wageId}/item/list")
    public R<List<WageItemPO>> listWageItems(@PathVariable String wageId) {
        return R.ok(personnelService.listWageItemByWageId(wageId));
    }

    @Operation(summary = "工资明细列表（按员工ID）")
    @SaCheckPermission("personnel:wage:query")
    @GetMapping("/employee/{employeeId}/wage/list")
    public R<List<WageItemPO>> listEmployeeWages(@PathVariable String employeeId) {
        return R.ok(personnelService.listWageItemByEmployeeId(employeeId));
    }

    @Operation(summary = "保存工资明细（批量）")
    @SaCheckPermission("personnel:wage:add")
    @PostMapping("/wage/item/batch")
    public R<Void> saveWageItems(@Validated @RequestBody WageItemDTO dto) {
        boolean ok = personnelService.saveWageItems(dto.getItems());
        return ok ? R.ok() : R.fail("保存失败");
    }

    @Operation(summary = "保存单条工资明细")
    @SaCheckPermission("personnel:wage:add")
    @PostMapping("/wage/item")
    public R<Void> saveWageItem(@Validated @RequestBody WageItemPO item) {
        boolean ok = personnelService.saveWageItem(item);
        return ok ? R.ok() : R.fail("保存失败");
    }

    @Operation(summary = "删除工资明细")
    @SaCheckPermission("personnel:wage:remove")
    @DeleteMapping("/wage/item/{id}")
    public R<Void> deleteWageItem(@PathVariable String id) {
        boolean ok = personnelService.deleteWageItem(id);
        return ok ? R.ok() : R.fail("删除失败");
    }

    // ==================== 合同管理 ====================

    @Operation(summary = "合同列表（分页）")
    @SaCheckPermission("personnel:contract:list")
    @PostMapping("/emp-contract/page")
    public R<ContractListVO> pageContract(@Validated @RequestBody ContractQueryDTO query) {
        return R.ok(personnelService.pageContract(query));
    }

    @Operation(summary = "合同列表")
    @SaCheckPermission("personnel:contract:list")
    @PostMapping("/emp-contract/list")
    public R<List<PersonnelContractPO>> listContract(@RequestBody Map<String, Object> params) {
        return R.ok(personnelService.listContract(params));
    }

    @Operation(summary = "合同详情")
    @SaCheckPermission("personnel:contract:query")
    @GetMapping("/emp-contract/{id}")
    public R<PersonnelContractPO> getContract(@PathVariable String id) {
        return R.ok(personnelService.getContractById(id));
    }

    @Operation(summary = "合同详情（含倒计时）")
    @SaCheckPermission("personnel:contract:query")
    @GetMapping("/emp-contract/{id}/detail")
    public R<ContractDetailVO> getContractDetail(@PathVariable String id) {
        return R.ok(personnelService.getContractDetail(id));
    }

    @Operation(summary = "保存合同")
    @SaCheckPermission("personnel:contract:add")
    @PostMapping("/emp-contract")
    public R<Void> saveContract(@Validated @RequestBody PersonnelContractPO contract) {
        boolean ok = personnelService.saveContract(contract);
        return ok ? R.ok() : R.fail("保存失败");
    }

    @Operation(summary = "更新合同")
    @SaCheckPermission("personnel:contract:edit")
    @PutMapping("/emp-contract/{id}")
    public R<Void> updateContract(@PathVariable String id, @Validated @RequestBody PersonnelContractPO contract) {
        contract.setId(id);
        boolean ok = personnelService.updateContract(contract);
        return ok ? R.ok() : R.fail("更新失败");
    }

    @Operation(summary = "删除合同")
    @SaCheckPermission("personnel:contract:remove")
    @DeleteMapping("/emp-contract/{id}")
    public R<Void> deleteContract(@PathVariable String id) {
        boolean ok = personnelService.deleteContract(id);
        return ok ? R.ok() : R.fail("删除失败");
    }

    @Operation(summary = "员工合同列表")
    @SaCheckPermission("personnel:contract:query")
    @GetMapping("/employee/{employeeId}/contract/list")
    public R<List<PersonnelContractPO>> listEmployeeContracts(@PathVariable String employeeId) {
        return R.ok(personnelService.listContractByEmployeeId(employeeId));
    }

    @Operation(summary = "合同统计")
    @SaCheckPermission("personnel:contract:query")
    @GetMapping("/emp-contract/stats")
    public R<ContractStatsVO> getContractStats() {
        return R.ok(personnelService.getContractStats());
    }

    @Operation(summary = "合同倒计时计算")
    @SaCheckPermission("personnel:contract:query")
    @GetMapping("/emp-contract/countdown")
    public R<ContractCountdownVO> calculateContractCountdown(
            @Parameter(description = "合同到期日期(YYYY-MM-DD)") @RequestParam String endDate) {
        return R.ok(personnelService.calculateContractCountdown(endDate));
    }

    // ==================== 批量导入导出 ====================

    @Operation(summary = "批量导入员工")
    @SaCheckPermission("personnel:employee:import")
    @PostMapping("/employee/import")
    public R<ImportResultDTO> importEmployees(@Validated @RequestBody EmployeeImportDTO importDTO) {
        return R.ok(personnelService.importEmployees(importDTO));
    }

    @Operation(summary = "导出员工Excel")
    @SaCheckPermission("personnel:employee:export")
    @PostMapping("/employee/export")
    public R<byte[]> exportEmployees(@Validated @RequestBody EmployeeQueryDTO query) {
        byte[] data = personnelService.exportEmployees(query);
        return R.ok(data);
    }

    @Operation(summary = "下载员工导入模板")
    @SaCheckPermission("personnel:employee:import")
    @GetMapping("/employee/template")
    public R<byte[]> getImportTemplate() {
        byte[] data = personnelService.getImportTemplate();
        return R.ok(data);
    }

    @Operation(summary = "导出工资单Excel")
    @SaCheckPermission("personnel:wage:export")
    @GetMapping("/wage/{id}/export")
    public R<byte[]> exportWage(@PathVariable String id) {
        byte[] data = personnelService.exportWage(id);
        return R.ok(data);
    }

    @Operation(summary = "获取工资导入模板")
    @SaCheckPermission("personnel:wage:import")
    @GetMapping("/wage/template")
    public R<byte[]> getWageImportTemplate() {
        byte[] data = personnelService.getWageImportTemplate();
        return R.ok(data);
    }

    // ==================== 统计接口 ====================

    @Operation(summary = "人事统计（首页仪表盘）")
    @SaCheckPermission("personnel:stat:query")
    @GetMapping("/stats")
    public R<PersonnelStatsVO> getPersonnelStats() {
        return R.ok(personnelService.getPersonnelStats());
    }
}
