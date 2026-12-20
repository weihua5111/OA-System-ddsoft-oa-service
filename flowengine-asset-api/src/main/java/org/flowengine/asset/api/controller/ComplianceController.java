package org.flowengine.asset.api.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.ComplianceDeviceSaveDTO;
import org.flowengine.asset.application.dto.F0OperationDTOs.CertificateDTO;
import org.flowengine.asset.application.dto.F0OperationDTOs.VerifyLogDTO;
import org.flowengine.asset.application.service.ComplianceAppService;
import org.flowengine.asset.application.vo.ComplianceDeviceVO;
import org.flowengine.asset.application.vo.InspectCertVO;
import org.flowengine.asset.domain.model.query.ComplianceDeviceQuery;
import org.flowengine.common.core.domain.R;
import org.flowengine.domain.model.common.PageResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** F0-5 专项台账接口。 */
@SaCheckLogin
@RestController("assetComplianceController")
@RequestMapping("/asset/compliance")
@RequiredArgsConstructor
public class ComplianceController {

    private final ComplianceAppService service;

    @SaCheckPermission("asset:compliance:list")
    @GetMapping("/page")
    public R<PageResult<ComplianceDeviceVO>> page(@RequestParam(defaultValue = "1") int pageNum,
                                                  @RequestParam(defaultValue = "20") int pageSize,
                                                  @RequestParam(required = false) String keyword,
                                                  @RequestParam(required = false) String deviceType,
                                                  @RequestParam(required = false) String status) {
        return R.ok(service.page(AssetContextFactory.current(), pageNum, pageSize, new ComplianceDeviceQuery(keyword, deviceType, status)));
    }

    @SaCheckPermission("asset:compliance:add")
    @PostMapping
    public R<ComplianceDeviceVO> create(@RequestBody ComplianceDeviceSaveDTO dto) {
        return R.ok(service.create(AssetContextFactory.current(), dto));
    }

    @SaCheckPermission("asset:compliance:edit")
    @PutMapping("/{id}")
    public R<ComplianceDeviceVO> update(@PathVariable String id, @RequestBody ComplianceDeviceSaveDTO dto) {
        return R.ok(service.update(AssetContextFactory.current(), id, dto));
    }

    @SaCheckPermission("asset:compliance:list")
    @GetMapping("/{id}/verify-logs")
    public R<PageResult<InspectCertVO>> verifyLogs(@PathVariable String id,
                                                   @RequestParam(defaultValue = "1") int pageNum,
                                                   @RequestParam(defaultValue = "20") int pageSize) {
        return R.ok(service.verifyLogs(AssetContextFactory.current(), id, pageNum, pageSize));
    }

    @SaCheckPermission("asset:compliance:verify")
    @PostMapping("/{id}/verify-log")
    public R<InspectCertVO> addVerifyLog(@PathVariable String id, @RequestBody VerifyLogDTO dto) {
        return R.ok(service.addVerifyLog(AssetContextFactory.current(), id, dto));
    }

    @SaCheckPermission("asset:compliance:verify")
    @PostMapping("/{id}/certificate")
    public R<InspectCertVO> uploadCertificate(@PathVariable String id, @RequestBody CertificateDTO dto) {
        return R.ok(service.uploadCertificate(AssetContextFactory.current(), id, dto));
    }

    @SaCheckPermission("asset:compliance:list")
    @GetMapping("/due-alerts")
    public R<List<ComplianceDeviceVO>> dueAlerts(@RequestParam(defaultValue = "30") int leadDays) {
        return R.ok(service.dueAlerts(AssetContextFactory.current(), leadDays));
    }
}
