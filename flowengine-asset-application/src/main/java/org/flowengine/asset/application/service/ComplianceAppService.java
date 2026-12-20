package org.flowengine.asset.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.AssetContext;
import org.flowengine.asset.application.dto.F0OperationDTOs.CertificateDTO;
import org.flowengine.asset.application.dto.F0OperationDTOs.VerifyLogDTO;
import org.flowengine.asset.application.dto.ComplianceDeviceSaveDTO;
import org.flowengine.asset.application.vo.ComplianceDeviceVO;
import org.flowengine.asset.application.vo.InspectCertVO;
import org.flowengine.asset.domain.model.entity.AssetComplianceDevice;
import org.flowengine.asset.domain.model.entity.AssetInspectCert;
import org.flowengine.asset.domain.model.query.ComplianceDeviceQuery;
import org.flowengine.asset.domain.model.query.InspectCertQuery;
import org.flowengine.asset.domain.model.repository.AssetComplianceDeviceRepository;
import org.flowengine.asset.domain.model.repository.AssetInspectCertRepository;
import org.flowengine.asset.domain.service.F0Policies;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.domain.model.common.PageResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * F0-5 专项台账编排。为什么检定记录与到期预警分离：预警是只读派生视图，
 * 由下次到期日期与提前天数计算，不改台账状态，避免定时任务污染业务数据。
 */
@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class ComplianceAppService {

    private final AssetComplianceDeviceRepository deviceRepository;
    private final AssetInspectCertRepository certRepository;
    private final AssetLogWriter logWriter;

    public PageResult<ComplianceDeviceVO> page(AssetContext ctx, int pageNum, int pageSize, ComplianceDeviceQuery query) {
        return F0Page.map(deviceRepository.selectPage(ctx.tenantId(), pageNum, F0Policies.checkPageSize(pageSize), query),
                F0Assembler::complianceDevice);
    }

    public ComplianceDeviceVO create(AssetContext ctx, ComplianceDeviceSaveDTO dto) {
        if (dto.deviceNo() == null || dto.deviceNo().isBlank()) {
            throw new ServiceException("[ASSET_001] 台账编号不能为空");
        }
        if (deviceRepository.findByDeviceNo(ctx.tenantId(), dto.deviceNo()).isPresent()) {
            throw new ServiceException("[ASSET_009] 台账编号已存在：" + dto.deviceNo());
        }
        AssetComplianceDevice device = new AssetComplianceDevice();
        applyFields(device, dto);
        device.setTenantId(ctx.tenantId());
        device.setStatus("ACTIVE");
        device.setCreateBy(ctx.userId());
        device.setCreateTime(LocalDateTime.now());
        AssetComplianceDevice saved = deviceRepository.save(device);
        logWriter.audit(ctx, "fe_asset_compliance_device", saved.getId(), "ADD", Map.of(),
                Map.of("deviceNo", saved.getDeviceNo(), "deviceType", saved.getDeviceType()));
        return F0Assembler.complianceDevice(saved);
    }

    public ComplianceDeviceVO update(AssetContext ctx, String id, ComplianceDeviceSaveDTO dto) {
        AssetComplianceDevice device = require(ctx, id);
        Map<String, Object> before = Map.of("deviceNo", device.getDeviceNo(), "nextVerifyDate",
                device.getNextVerifyDate() == null ? "" : device.getNextVerifyDate().toString());
        applyFields(device, dto);
        device.setUpdateBy(ctx.userId());
        device.setUpdateTime(LocalDateTime.now());
        AssetComplianceDevice saved = deviceRepository.save(device);
        logWriter.audit(ctx, "fe_asset_compliance_device", saved.getId(), "EDIT", before,
                Map.of("deviceNo", saved.getDeviceNo(), "nextVerifyDate",
                        saved.getNextVerifyDate() == null ? "" : saved.getNextVerifyDate().toString()));
        return F0Assembler.complianceDevice(saved);
    }

    /** 检定记录：追加一条证书/检定历史，并把最新到期日与证书号回写台账。 */
    public InspectCertVO addVerifyLog(AssetContext ctx, String deviceId, VerifyLogDTO dto) {
        AssetComplianceDevice device = require(ctx, deviceId);
        AssetInspectCert cert = new AssetInspectCert();
        cert.setTenantId(ctx.tenantId());
        cert.setDeviceId(device.getId());
        cert.setDeviceNo(device.getDeviceNo());
        cert.setCertNo(dto.certNo());
        cert.setCertType(dto.certType());
        cert.setCertFileId(AssetIds.parseOptional(dto.certFileId()));
        cert.setIssueDate(parseDate(dto.issueDate()));
        cert.setExpireDate(parseDate(dto.expireDate()));
        cert.setVerifyOrg(dto.verifyOrg());
        cert.setVerifyResult(dto.verifyResult());
        cert.setOperatorId(ctx.userId());
        cert.setRemark(dto.remark());
        cert.setCreateBy(ctx.userId());
        cert.setCreateTime(LocalDateTime.now());
        AssetInspectCert saved = certRepository.save(cert);
        Map<String, Object> before = new HashMap<>();
        before.put("certNo", device.getCertNo() == null ? "" : device.getCertNo());
        before.put("nextVerifyDate", device.getNextVerifyDate() == null ? "" : device.getNextVerifyDate().toString());
        // 检定后按下次到期 = 检定日 + 周期月数回写
        if (cert.getIssueDate() != null && device.getCycleMonth() != null) {
            device.setLastVerifyDate(cert.getIssueDate());
            device.setNextVerifyDate(cert.getIssueDate().plusMonths(device.getCycleMonth()));
        }
        device.setCertNo(dto.certNo());
        device.setVerifyOrg(dto.verifyOrg());
        device.setUpdateBy(ctx.userId());
        device.setUpdateTime(LocalDateTime.now());
        deviceRepository.save(device);
        logWriter.audit(ctx, "fe_asset_inspection_certificate", saved.getId(), "ADD", Map.of(),
                Map.of("deviceNo", saved.getDeviceNo(), "certNo", saved.getCertNo()));
        logWriter.audit(ctx, "fe_asset_compliance_device", device.getId(), "VERIFY", before,
                Map.of("certNo", device.getCertNo(), "nextVerifyDate",
                        device.getNextVerifyDate() == null ? "" : device.getNextVerifyDate().toString()));
        return F0Assembler.inspectCert(saved);
    }

    /** 证书上传：记录附件ID到最新检定记录（没有记录时创建一条占位）。 */
    public InspectCertVO uploadCertificate(AssetContext ctx, String deviceId, CertificateDTO dto) {
        AssetComplianceDevice device = require(ctx, deviceId);
        List<AssetInspectCert> certs = certRepository.findByDeviceId(ctx.tenantId(), device.getId());
        AssetInspectCert cert;
        if (certs.isEmpty()) {
            cert = new AssetInspectCert();
            cert.setTenantId(ctx.tenantId());
            cert.setDeviceId(device.getId());
            cert.setDeviceNo(device.getDeviceNo());
            cert.setCertType("CERTIFICATE");
        } else {
            cert = certs.get(certs.size() - 1);
        }
        cert.setCertFileId(AssetIds.parse(dto.certFileId()));
        cert.setUpdateBy(ctx.userId());
        cert.setUpdateTime(LocalDateTime.now());
        AssetInspectCert saved = certRepository.save(cert);
        logWriter.audit(ctx, "fe_asset_inspection_certificate", saved.getId(), "UPLOAD_CERT", Map.of(),
                Map.of("certFileId", dto.certFileId()));
        return F0Assembler.inspectCert(saved);
    }

    public PageResult<InspectCertVO> verifyLogs(AssetContext ctx, String deviceId, int pageNum, int pageSize) {
        AssetComplianceDevice device = require(ctx, deviceId);
        List<InspectCertVO> rows = certRepository.findByDeviceId(ctx.tenantId(), device.getId()).stream()
                .map(F0Assembler::inspectCert).toList();
        return PageResult.of(rows, rows.size(), pageNum, F0Policies.checkPageSize(pageSize));
    }

    /** 到期预警：复用统一窗口规则，返回未来 leadDays 天内到期的设备。 */
    public List<ComplianceDeviceVO> dueAlerts(AssetContext ctx, int leadDays) {
        LocalDate today = LocalDate.now();
        LocalDate windowEnd = F0Policies.alertWindow(leadDays);
        // findDueBefore 使用 [today-1, windowEnd] 覆盖今天到期
        return deviceRepository.findDueBefore(ctx.tenantId(), today.minusDays(1), windowEnd).stream()
                .map(d -> {
                    ComplianceDeviceVO vo = F0Assembler.complianceDevice(d);
                    if (d.getNextVerifyDate() != null) {
                        vo.setRemark("距到期 " + ChronoUnit.DAYS.between(today, d.getNextVerifyDate()) + " 天"
                                + (vo.getRemark() == null ? "" : "；" + vo.getRemark()));
                    }
                    return vo;
                }).toList();
    }

    // ---------- 内部 ----------
    private AssetComplianceDevice require(AssetContext ctx, String id) {
        return deviceRepository.findById(ctx.tenantId(), AssetIds.parse(id))
                .orElseThrow(() -> new ServiceException("[ASSET_002] 台账设备不存在"));
    }

    private void applyFields(AssetComplianceDevice device, ComplianceDeviceSaveDTO dto) {
        device.setDeviceNo(dto.deviceNo());
        device.setAssetId(AssetIds.parseOptional(dto.assetId()));
        device.setAssetNo(dto.assetNo());
        device.setDeviceName(dto.deviceName());
        device.setDeviceType(dto.deviceType());
        device.setSpec(dto.spec());
        device.setCycleMonth(dto.cycleMonth() == null || dto.cycleMonth().isBlank() ? null : Integer.valueOf(dto.cycleMonth()));
        device.setLastVerifyDate(parseDate(dto.lastVerifyDate()));
        device.setNextVerifyDate(parseDate(dto.nextVerifyDate()));
        device.setCertNo(dto.certNo());
        device.setVerifyOrg(dto.verifyOrg());
        device.setCustodianId(AssetIds.parseOptional(dto.custodianId()));
        device.setRemark(dto.remark());
    }

    private LocalDate parseDate(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(value);
        } catch (Exception e) {
            throw new ServiceException("[ASSET_001] 日期格式应为 YYYY-MM-DD：" + value);
        }
    }
}
