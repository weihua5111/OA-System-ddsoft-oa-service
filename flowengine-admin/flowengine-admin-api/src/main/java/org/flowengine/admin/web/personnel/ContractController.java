package org.flowengine.admin.web.personnel;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.admin.application.personnel.service.PersonnelService;
import org.flowengine.admin.domain.model.personnel.entity.PersonnelContractPO;
import org.flowengine.admin.web.personnel.dto.*;
import org.flowengine.admin.web.personnel.vo.*;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 合同管理 Controller
 * RESTful API: /system/contract/*
 *
 * @author 陈伟华
 */
@Slf4j
@Validated
@RestController("feContractController")
@RequestMapping("/fe/personnel/contract")
@RequiredArgsConstructor
@Tag(name = "合同管理", description = "劳动合同管理接口")
public class ContractController {

    private final PersonnelService personnelService;

    @Operation(summary = "合同列表（分页）", description = "分页/条件查询合同列表")
    @SaCheckPermission("personnel:contract:list")
    @PostMapping("/list")
    public R<ContractListVO> listContract(@Validated @RequestBody ContractQueryDTO query) {
        return R.ok(personnelService.pageContract(query));
    }

    @Operation(summary = "合同统计")
    @SaCheckPermission("personnel:contract:query")
    @GetMapping("/statistics")
    public R<ContractStatsVO> getContractStatistics() {
        return R.ok(personnelService.getContractStats());
    }

    @Operation(summary = "合同详情")
    @SaCheckPermission("personnel:contract:query")
    @GetMapping("/{id}")
    public R<ContractDetailVO> getContractDetail(@PathVariable String id) {
        ContractDetailVO detail = personnelService.getContractDetail(id);
        return detail != null ? R.ok(detail) : R.fail("合同不存在");
    }

    @Operation(summary = "创建合同")
    @SaCheckPermission("personnel:contract:add")
    @PostMapping
    public R<String> createContract(@Valid @RequestBody PersonnelContractPO contract) {
        boolean ok = personnelService.saveContract(contract);
        return ok ? R.ok(contract.getId(), "创建成功") : R.fail("创建失败");
    }

    @Operation(summary = "更新合同")
    @SaCheckPermission("personnel:contract:edit")
    @PutMapping("/{id}")
    public R<Void> updateContract(@PathVariable String id, @Valid @RequestBody PersonnelContractPO contract) {
        contract.setId(id);
        boolean ok = personnelService.updateContract(contract);
        return ok ? R.ok() : R.fail("更新失败");
    }

    @Operation(summary = "删除合同")
    @SaCheckPermission("personnel:contract:remove")
    @DeleteMapping("/{id}")
    public R<Void> deleteContract(@PathVariable String id) {
        boolean ok = personnelService.deleteContract(id);
        return ok ? R.ok() : R.fail("删除失败");
    }

    @Operation(summary = "签署合同")
    @SaCheckPermission("personnel:contract:sign")
    @PostMapping("/{id}/sign")
    public R<Void> signContract(
            @PathVariable String id,
            @RequestBody(required = false) ContractSignDTO signDTO) {
        String signBy = signDTO != null ? signDTO.getSignBy() : null;
        String signByName = signDTO != null ? signDTO.getSignByName() : "未知";
        String signature = signDTO != null ? signDTO.getSignature() : null;
        boolean ok = personnelService.signContract(id, signBy, signByName, signature);
        return ok ? R.ok() : R.fail("签署失败");
    }

    @Operation(summary = "终止合同")
    @SaCheckPermission("personnel:contract:terminate")
    @PostMapping("/{id}/terminate")
    public R<Void> terminateContract(
            @PathVariable String id,
            @Valid @RequestBody ContractTerminateDTO terminateDTO) {
        boolean ok = personnelService.terminateContract(
                id,
                terminateDTO.getTerminateReason(),
                terminateDTO.getTerminateBy(),
                terminateDTO.getTerminateByName());
        return ok ? R.ok() : R.fail("终止失败");
    }

    @Operation(summary = "合同倒计时计算")
    @SaCheckPermission("personnel:contract:query")
    @GetMapping("/countdown")
    public R<ContractCountdownVO> calculateCountdown(
            @Parameter(description = "合同到期日期(YYYY-MM-DD)") @RequestParam String endDate) {
        return R.ok(personnelService.calculateContractCountdown(endDate));
    }

    @Operation(summary = "导出合同Excel")
    @SaCheckPermission("personnel:contract:export")
    @PostMapping("/export")
    public R<byte[]> exportContracts(@RequestBody(required = false) ContractQueryDTO query) {
        byte[] data = new byte[0];
        return R.ok(data);
    }

    @Operation(summary = "删除合同附件")
    @SaCheckPermission("personnel:contract:edit")
    @DeleteMapping("/file/{fileId}")
    public R<Void> deleteContractFile(@PathVariable String fileId) {
        return R.ok();
    }
}
