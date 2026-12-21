package org.flowengine.asset.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.AssetContext;
import org.flowengine.asset.application.dto.DcimOperationDTOs.*;
import org.flowengine.asset.application.dto.*;
import org.flowengine.asset.application.vo.*;
import org.flowengine.asset.domain.enums.EventType;
import org.flowengine.asset.domain.model.entity.*;
import org.flowengine.asset.domain.model.query.DcimQuery;
import org.flowengine.asset.domain.model.repository.*;
import org.flowengine.asset.domain.service.F0Policies;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.domain.model.common.PageResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * DCIM 编排。为什么单事务：状态流转、告警闭环等动作同时写主记录与审计/事件流水，
 * 必须一起成功或一起回滚；所有查询强制带租户与 del_flag 过滤，写操作统一留痕。
 */
@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class DcimAppService {
    private final DcimCategoryRepository categoryRepository;
    private final DcimSpaceNodeRepository spaceRepository;
    private final DcimDeviceExtRepository deviceRepository;
    private final DcimLifecycleEventRepository lifecycleRepository;
    private final DcimMaintContractRepository maintRepository;
    private final DcimRackCapRepository rackCapRepository;
    private final DcimMonitorPointRepository monitorRepository;
    private final DcimAlertEventRepository alertRepository;
    private final DcimEnergyMetricRepository energyRepository;
    private final DcimChangeOrderRepository changeRepository;
    private final DcimOobTaskRepository oobRepository;
    private final DcimDutyRosterRepository dutyRepository;
    private final DcimDataPermissionRepository permissionRepository;
    private final DcimDualControlRepository dualRepository;
    private final DcimVisitorBookingRepository visitorRepository;
    private final DcimDiscoveryTaskRepository discoveryRepository;
    private final DcimDiscoveryDiffRepository diffRepository;
    private final DcimReportRepository reportRepository;
    private final DcimFloorplanRepository floorplanRepository;
    private final AssetLogWriter logWriter;
    // ---------- DCIM 设备品类字典 ----------
    public PageResult<DcimCategoryVO> categoryPage(AssetContext ctx, int pageNum, int pageSize, DcimQuery query) {
        return F0Page.map(categoryRepository.selectPage(ctx.tenantId(), pageNum, F0Policies.checkPageSize(pageSize), query),
                DcimAssembler::category);
    }
    public DcimCategoryVO categoryCreate(AssetContext ctx, DcimCategorySaveDTO dto) {
        DcimCategory e = new DcimCategory();
        e.setCategoryCode(dto.categoryCode());
        e.setCategoryName(dto.categoryName());
        e.setUDefault(dto.uDefault());
        e.setPowerDefaultKw(dto.powerDefaultKw());
        e.setRemark(dto.remark());
        e.setTenantId(ctx.tenantId());
        e.setCreateBy(ctx.userId());
        e.setCreateTime(LocalDateTime.now());
        DcimCategory saved = categoryRepository.save(e);
        logWriter.audit(ctx, "fe_dcim_category", saved.getId(), "ADD", Map.of(), Map.of());
        return DcimAssembler.category(saved);
    }
    public DcimCategoryVO categoryUpdate(AssetContext ctx, String id, DcimCategorySaveDTO dto) {
        DcimCategory e = requireCategory(ctx, id);
        e.setCategoryCode(dto.categoryCode());
        e.setCategoryName(dto.categoryName());
        e.setUDefault(dto.uDefault());
        e.setPowerDefaultKw(dto.powerDefaultKw());
        e.setRemark(dto.remark());
        e.setUpdateBy(ctx.userId());
        e.setUpdateTime(LocalDateTime.now());
        DcimCategory saved = categoryRepository.save(e);
        logWriter.audit(ctx, "fe_dcim_category", saved.getId(), "EDIT", Map.of(), Map.of());
        return DcimAssembler.category(saved);
    }
    public void categoryRemove(AssetContext ctx, String id) {
        DcimCategory e = requireCategory(ctx, id);
        logWriter.audit(ctx, "fe_dcim_category", e.getId(), "REMOVE", Map.of(), Map.of());
        e.setDelFlag("1");
        e.setUpdateBy(ctx.userId());
        e.setUpdateTime(LocalDateTime.now());
        categoryRepository.save(e);
    }
    public DcimCategoryVO categoryGet(AssetContext ctx, String id) {
        return DcimAssembler.category(requireCategory(ctx, id));
    }
    private DcimCategory requireCategory(AssetContext ctx, String id) {
        return categoryRepository.findById(ctx.tenantId(), AssetIds.parse(id))
                .orElseThrow(() -> new ServiceException("[ASSET_002] 记录不存在"));
    }
    // ---------- DCIM 四级空间节点 ----------
    public PageResult<DcimSpaceNodeVO> spacePage(AssetContext ctx, int pageNum, int pageSize, DcimQuery query) {
        return F0Page.map(spaceRepository.selectPage(ctx.tenantId(), pageNum, F0Policies.checkPageSize(pageSize), query),
                DcimAssembler::space);
    }
    public DcimSpaceNodeVO spaceCreate(AssetContext ctx, DcimSpaceNodeSaveDTO dto) {
        DcimSpaceNode e = new DcimSpaceNode();
        e.setNodeName(dto.nodeName());
        e.setNodeType(dto.nodeType());
        e.setParentId(dto.parentId());
        e.setRackId(dto.rackId());
        e.setRemark(dto.remark());
        e.setTenantId(ctx.tenantId());
        e.setCreateBy(ctx.userId());
        e.setCreateTime(LocalDateTime.now());
        DcimSpaceNode saved = spaceRepository.save(e);
        logWriter.audit(ctx, "fe_dcim_space_node", saved.getId(), "ADD", Map.of(), Map.of());
        return DcimAssembler.space(saved);
    }
    public DcimSpaceNodeVO spaceUpdate(AssetContext ctx, String id, DcimSpaceNodeSaveDTO dto) {
        DcimSpaceNode e = requireSpace(ctx, id);
        e.setNodeName(dto.nodeName());
        e.setNodeType(dto.nodeType());
        e.setParentId(dto.parentId());
        e.setRackId(dto.rackId());
        e.setRemark(dto.remark());
        e.setUpdateBy(ctx.userId());
        e.setUpdateTime(LocalDateTime.now());
        DcimSpaceNode saved = spaceRepository.save(e);
        logWriter.audit(ctx, "fe_dcim_space_node", saved.getId(), "EDIT", Map.of(), Map.of());
        return DcimAssembler.space(saved);
    }
    public void spaceRemove(AssetContext ctx, String id) {
        DcimSpaceNode e = requireSpace(ctx, id);
        logWriter.audit(ctx, "fe_dcim_space_node", e.getId(), "REMOVE", Map.of(), Map.of());
        e.setDelFlag("1");
        e.setUpdateBy(ctx.userId());
        e.setUpdateTime(LocalDateTime.now());
        spaceRepository.save(e);
    }
    public DcimSpaceNodeVO spaceGet(AssetContext ctx, String id) {
        return DcimAssembler.space(requireSpace(ctx, id));
    }
    private DcimSpaceNode requireSpace(AssetContext ctx, String id) {
        return spaceRepository.findById(ctx.tenantId(), AssetIds.parse(id))
                .orElseThrow(() -> new ServiceException("[ASSET_002] 记录不存在"));
    }
    // ---------- DCIM 设备扩展 ----------
    public PageResult<DcimDeviceExtVO> devicePage(AssetContext ctx, int pageNum, int pageSize, DcimQuery query) {
        return F0Page.map(deviceRepository.selectPage(ctx.tenantId(), pageNum, F0Policies.checkPageSize(pageSize), query),
                DcimAssembler::device);
    }
    public DcimDeviceExtVO deviceCreate(AssetContext ctx, DcimDeviceExtSaveDTO dto) {
        if (dto.name() == null || dto.name().isBlank()) {
            throw new ServiceException("[ASSET_001] 设备名称不能为空");
        }
        DcimDeviceExt e = new DcimDeviceExt();
        applyDevice(e, dto);
        e.setTenantId(ctx.tenantId());
        e.setCreateBy(ctx.userId());
        e.setCreateTime(LocalDateTime.now());
        DcimDeviceExt saved = deviceRepository.save(e);
        logWriter.audit(ctx, "fe_dcim_device_ext", saved.getId(), "ADD", Map.of(), Map.of("code", String.valueOf(saved.getCode())));
        return DcimAssembler.device(saved);
    }
    public DcimDeviceExtVO deviceUpdate(AssetContext ctx, String id, DcimDeviceExtSaveDTO dto) {
        DcimDeviceExt e = requireDevice(ctx, id);
        applyDevice(e, dto);
        e.setUpdateBy(ctx.userId());
        e.setUpdateTime(LocalDateTime.now());
        DcimDeviceExt saved = deviceRepository.save(e);
        logWriter.audit(ctx, "fe_dcim_device_ext", saved.getId(), "EDIT", Map.of(), Map.of());
        return DcimAssembler.device(saved);
    }
    private void applyDevice(DcimDeviceExt e, DcimDeviceExtSaveDTO dto) {
        e.setAssetId(dto.assetId());
        e.setCode(dto.code());
        e.setName(dto.name());
        e.setCategory(dto.category());
        e.setCategoryCode(dto.categoryCode());
        e.setBrand(dto.brand());
        e.setModel(dto.model());
        e.setSerialNo(dto.serialNo());
        e.setMgmtIp(dto.mgmtIp());
        e.setBmcIp(dto.bmcIp());
        e.setBusinessSystem(dto.businessSystem());
        e.setDepartment(dto.department());
        if (dto.status() != null && !dto.status().isBlank()) {
            e.setStatus(dto.status());
        } else if (e.getStatus() == null || e.getStatus().isBlank()) {
            e.setStatus("在用");
        }
        e.setOwner(dto.owner());
        e.setLocation(dto.location());
        e.setRackId(dto.rackId());
        e.setUStart(dto.uStart());
        e.setUCount(dto.uCount());
        e.setPowerKw(dto.powerKw());
        e.setWeightKg(dto.weightKg());
        e.setWarrantyEnd(dto.warrantyEnd());
        e.setContractNo(dto.contractNo());
        e.setSupplier(dto.supplier());
        e.setPurchaseDate(dto.purchaseDate());
        e.setLabelNo(dto.labelNo());
        e.setCriticality(dto.criticality());
        e.setMaintContractId(dto.maintContractId());
    }
    public void deviceRemove(AssetContext ctx, String id) {
        DcimDeviceExt e = requireDevice(ctx, id);
        logWriter.audit(ctx, "fe_dcim_device_ext", e.getId(), "REMOVE", Map.of(), Map.of());
        e.setDelFlag("1");
        e.setUpdateBy(ctx.userId());
        e.setUpdateTime(LocalDateTime.now());
        deviceRepository.save(e);
    }
    public DcimDeviceExtVO deviceGet(AssetContext ctx, String id) {
        return DcimAssembler.device(requireDevice(ctx, id));
    }
    private DcimDeviceExt requireDevice(AssetContext ctx, String id) {
        return deviceRepository.findById(ctx.tenantId(), AssetIds.parse(id))
                .orElseThrow(() -> new ServiceException("[ASSET_002] 记录不存在"));
    }
    // ---------- DCIM 生命周期状态留痕 ----------
    public PageResult<DcimLifecycleEventVO> lifecyclePage(AssetContext ctx, int pageNum, int pageSize, DcimQuery query) {
        return F0Page.map(lifecycleRepository.selectPage(ctx.tenantId(), pageNum, F0Policies.checkPageSize(pageSize), query),
                DcimAssembler::lifecycle);
    }
    private DcimLifecycleEvent appendLifecycle(AssetContext ctx, DcimLifecycleEvent entity) {
        entity.setTenantId(ctx.tenantId());
        entity.setCreateBy(ctx.userId());
        entity.setCreateTime(LocalDateTime.now());
        return lifecycleRepository.save(entity);
    }
    // ---------- DCIM 维保合同 ----------
    public PageResult<DcimMaintContractVO> maintPage(AssetContext ctx, int pageNum, int pageSize, DcimQuery query) {
        return F0Page.map(maintRepository.selectPage(ctx.tenantId(), pageNum, F0Policies.checkPageSize(pageSize), query),
                DcimAssembler::maint);
    }
    public DcimMaintContractVO maintCreate(AssetContext ctx, DcimMaintContractSaveDTO dto) {
        DcimMaintContract e = new DcimMaintContract();
        e.setContractNo(dto.contractNo());
        e.setSupplier(dto.supplier());
        e.setStartDate(dto.startDate());
        e.setEndDate(dto.endDate());
        e.setDeviceIds(dto.deviceIds());
        e.setAmount(dto.amount());
        e.setReminderDays(dto.reminderDays());
        e.setStatus(dto.status());
        e.setTenantId(ctx.tenantId());
        e.setCreateBy(ctx.userId());
        e.setCreateTime(LocalDateTime.now());
        DcimMaintContract saved = maintRepository.save(e);
        logWriter.audit(ctx, "fe_dcim_maint_contract", saved.getId(), "ADD", Map.of(), Map.of());
        return DcimAssembler.maint(saved);
    }
    public DcimMaintContractVO maintUpdate(AssetContext ctx, String id, DcimMaintContractSaveDTO dto) {
        DcimMaintContract e = requireMaint(ctx, id);
        e.setContractNo(dto.contractNo());
        e.setSupplier(dto.supplier());
        e.setStartDate(dto.startDate());
        e.setEndDate(dto.endDate());
        e.setDeviceIds(dto.deviceIds());
        e.setAmount(dto.amount());
        e.setReminderDays(dto.reminderDays());
        e.setStatus(dto.status());
        e.setUpdateBy(ctx.userId());
        e.setUpdateTime(LocalDateTime.now());
        DcimMaintContract saved = maintRepository.save(e);
        logWriter.audit(ctx, "fe_dcim_maint_contract", saved.getId(), "EDIT", Map.of(), Map.of());
        return DcimAssembler.maint(saved);
    }
    public void maintRemove(AssetContext ctx, String id) {
        DcimMaintContract e = requireMaint(ctx, id);
        logWriter.audit(ctx, "fe_dcim_maint_contract", e.getId(), "REMOVE", Map.of(), Map.of());
        e.setDelFlag("1");
        e.setUpdateBy(ctx.userId());
        e.setUpdateTime(LocalDateTime.now());
        maintRepository.save(e);
    }
    public DcimMaintContractVO maintGet(AssetContext ctx, String id) {
        return DcimAssembler.maint(requireMaint(ctx, id));
    }
    private DcimMaintContract requireMaint(AssetContext ctx, String id) {
        return maintRepository.findById(ctx.tenantId(), AssetIds.parse(id))
                .orElseThrow(() -> new ServiceException("[ASSET_002] 记录不存在"));
    }
    // ---------- DCIM 机柜承重与功耗预算 ----------
    public PageResult<DcimRackCapVO> rackCapPage(AssetContext ctx, int pageNum, int pageSize, DcimQuery query) {
        return F0Page.map(rackCapRepository.selectPage(ctx.tenantId(), pageNum, F0Policies.checkPageSize(pageSize), query),
                DcimAssembler::rackCap);
    }
    public DcimRackCapVO rackCapCreate(AssetContext ctx, DcimRackCapSaveDTO dto) {
        DcimRackCap e = new DcimRackCap();
        e.setRackCode(dto.rackCode());
        e.setUTotal(dto.uTotal());
        e.setUUsed(dto.uUsed());
        e.setPowerBudgetKw(dto.powerBudgetKw());
        e.setPowerUsedKw(dto.powerUsedKw());
        e.setWeightLimitKg(dto.weightLimitKg());
        e.setWeightUsedKg(dto.weightUsedKg());
        e.setFrontView(dto.frontView());
        e.setRearView(dto.rearView());
        e.setTenantId(ctx.tenantId());
        e.setCreateBy(ctx.userId());
        e.setCreateTime(LocalDateTime.now());
        DcimRackCap saved = rackCapRepository.save(e);
        logWriter.audit(ctx, "fe_dcim_rack_cap", saved.getId(), "ADD", Map.of(), Map.of());
        return DcimAssembler.rackCap(saved);
    }
    public DcimRackCapVO rackCapUpdate(AssetContext ctx, String id, DcimRackCapSaveDTO dto) {
        DcimRackCap e = requireRackCap(ctx, id);
        e.setRackCode(dto.rackCode());
        e.setUTotal(dto.uTotal());
        e.setUUsed(dto.uUsed());
        e.setPowerBudgetKw(dto.powerBudgetKw());
        e.setPowerUsedKw(dto.powerUsedKw());
        e.setWeightLimitKg(dto.weightLimitKg());
        e.setWeightUsedKg(dto.weightUsedKg());
        e.setFrontView(dto.frontView());
        e.setRearView(dto.rearView());
        e.setUpdateBy(ctx.userId());
        e.setUpdateTime(LocalDateTime.now());
        DcimRackCap saved = rackCapRepository.save(e);
        logWriter.audit(ctx, "fe_dcim_rack_cap", saved.getId(), "EDIT", Map.of(), Map.of());
        return DcimAssembler.rackCap(saved);
    }
    public void rackCapRemove(AssetContext ctx, String id) {
        DcimRackCap e = requireRackCap(ctx, id);
        logWriter.audit(ctx, "fe_dcim_rack_cap", e.getId(), "REMOVE", Map.of(), Map.of());
        e.setDelFlag("1");
        e.setUpdateBy(ctx.userId());
        e.setUpdateTime(LocalDateTime.now());
        rackCapRepository.save(e);
    }
    public DcimRackCapVO rackCapGet(AssetContext ctx, String id) {
        return DcimAssembler.rackCap(requireRackCap(ctx, id));
    }
    private DcimRackCap requireRackCap(AssetContext ctx, String id) {
        return rackCapRepository.findById(ctx.tenantId(), AssetIds.parse(id))
                .orElseThrow(() -> new ServiceException("[ASSET_002] 记录不存在"));
    }
    // ---------- DCIM 动环监测点 ----------
    public PageResult<DcimMonitorPointVO> monitorPage(AssetContext ctx, int pageNum, int pageSize, DcimQuery query) {
        return F0Page.map(monitorRepository.selectPage(ctx.tenantId(), pageNum, F0Policies.checkPageSize(pageSize), query),
                DcimAssembler::monitor);
    }
    public DcimMonitorPointVO monitorCreate(AssetContext ctx, DcimMonitorPointSaveDTO dto) {
        DcimMonitorPoint e = new DcimMonitorPoint();
        e.setPointName(dto.pointName());
        e.setType(dto.type());
        e.setDeviceId(dto.deviceId());
        e.setIntegrationSource(dto.integrationSource());
        e.setThreshold(dto.threshold());
        e.setStatus(dto.status());
        e.setValue(dto.value());
        e.setIsDemo(dto.isDemo());
        e.setTenantId(ctx.tenantId());
        e.setCreateBy(ctx.userId());
        e.setCreateTime(LocalDateTime.now());
        DcimMonitorPoint saved = monitorRepository.save(e);
        logWriter.audit(ctx, "fe_dcim_monitor_point", saved.getId(), "ADD", Map.of(), Map.of());
        return DcimAssembler.monitor(saved);
    }
    public DcimMonitorPointVO monitorUpdate(AssetContext ctx, String id, DcimMonitorPointSaveDTO dto) {
        DcimMonitorPoint e = requireMonitor(ctx, id);
        e.setPointName(dto.pointName());
        e.setType(dto.type());
        e.setDeviceId(dto.deviceId());
        e.setIntegrationSource(dto.integrationSource());
        e.setThreshold(dto.threshold());
        e.setStatus(dto.status());
        e.setValue(dto.value());
        e.setIsDemo(dto.isDemo());
        e.setUpdateBy(ctx.userId());
        e.setUpdateTime(LocalDateTime.now());
        DcimMonitorPoint saved = monitorRepository.save(e);
        logWriter.audit(ctx, "fe_dcim_monitor_point", saved.getId(), "EDIT", Map.of(), Map.of());
        return DcimAssembler.monitor(saved);
    }
    public void monitorRemove(AssetContext ctx, String id) {
        DcimMonitorPoint e = requireMonitor(ctx, id);
        logWriter.audit(ctx, "fe_dcim_monitor_point", e.getId(), "REMOVE", Map.of(), Map.of());
        e.setDelFlag("1");
        e.setUpdateBy(ctx.userId());
        e.setUpdateTime(LocalDateTime.now());
        monitorRepository.save(e);
    }
    public DcimMonitorPointVO monitorGet(AssetContext ctx, String id) {
        return DcimAssembler.monitor(requireMonitor(ctx, id));
    }
    private DcimMonitorPoint requireMonitor(AssetContext ctx, String id) {
        return monitorRepository.findById(ctx.tenantId(), AssetIds.parse(id))
                .orElseThrow(() -> new ServiceException("[ASSET_002] 记录不存在"));
    }
    // ---------- DCIM 告警闭环 ----------
    public PageResult<DcimAlertEventVO> alertPage(AssetContext ctx, int pageNum, int pageSize, DcimQuery query) {
        return F0Page.map(alertRepository.selectPage(ctx.tenantId(), pageNum, F0Policies.checkPageSize(pageSize), query),
                DcimAssembler::alert);
    }
    public DcimAlertEventVO alertCreate(AssetContext ctx, DcimAlertEventSaveDTO dto) {
        DcimAlertEvent e = new DcimAlertEvent();
        e.setAlertNo(dto.alertNo());
        e.setPointId(dto.pointId());
        e.setLevel(dto.level());
        e.setMessage(dto.message());
        e.setTriggerTime(dto.triggerTime());
        e.setStatus(dto.status());
        e.setAssignee(dto.assignee());
        e.setDedupKey(dto.dedupKey());
        e.setSuppressed(dto.suppressed());
        e.setConfirmBy(dto.confirmBy());
        e.setConfirmTime(dto.confirmTime());
        e.setCloseRemark(dto.closeRemark());
        e.setCloseTime(dto.closeTime());
        e.setTenantId(ctx.tenantId());
        e.setCreateBy(ctx.userId());
        e.setCreateTime(LocalDateTime.now());
        DcimAlertEvent saved = alertRepository.save(e);
        logWriter.audit(ctx, "fe_dcim_alert_event", saved.getId(), "ADD", Map.of(), Map.of());
        return DcimAssembler.alert(saved);
    }
    public DcimAlertEventVO alertUpdate(AssetContext ctx, String id, DcimAlertEventSaveDTO dto) {
        DcimAlertEvent e = requireAlert(ctx, id);
        e.setAlertNo(dto.alertNo());
        e.setPointId(dto.pointId());
        e.setLevel(dto.level());
        e.setMessage(dto.message());
        e.setTriggerTime(dto.triggerTime());
        e.setStatus(dto.status());
        e.setAssignee(dto.assignee());
        e.setDedupKey(dto.dedupKey());
        e.setSuppressed(dto.suppressed());
        e.setConfirmBy(dto.confirmBy());
        e.setConfirmTime(dto.confirmTime());
        e.setCloseRemark(dto.closeRemark());
        e.setCloseTime(dto.closeTime());
        e.setUpdateBy(ctx.userId());
        e.setUpdateTime(LocalDateTime.now());
        DcimAlertEvent saved = alertRepository.save(e);
        logWriter.audit(ctx, "fe_dcim_alert_event", saved.getId(), "EDIT", Map.of(), Map.of());
        return DcimAssembler.alert(saved);
    }
    public void alertRemove(AssetContext ctx, String id) {
        DcimAlertEvent e = requireAlert(ctx, id);
        logWriter.audit(ctx, "fe_dcim_alert_event", e.getId(), "REMOVE", Map.of(), Map.of());
        e.setDelFlag("1");
        e.setUpdateBy(ctx.userId());
        e.setUpdateTime(LocalDateTime.now());
        alertRepository.save(e);
    }
    public DcimAlertEventVO alertGet(AssetContext ctx, String id) {
        return DcimAssembler.alert(requireAlert(ctx, id));
    }
    private DcimAlertEvent requireAlert(AssetContext ctx, String id) {
        return alertRepository.findById(ctx.tenantId(), AssetIds.parse(id))
                .orElseThrow(() -> new ServiceException("[ASSET_002] 记录不存在"));
    }
    // ---------- DCIM 能效指标 ----------
    public PageResult<DcimEnergyMetricVO> energyPage(AssetContext ctx, int pageNum, int pageSize, DcimQuery query) {
        return F0Page.map(energyRepository.selectPage(ctx.tenantId(), pageNum, F0Policies.checkPageSize(pageSize), query),
                DcimAssembler::energy);
    }
    public DcimEnergyMetricVO energyCreate(AssetContext ctx, DcimEnergyMetricSaveDTO dto) {
        DcimEnergyMetric e = new DcimEnergyMetric();
        e.setStatDate(dto.statDate());
        e.setRackId(dto.rackId());
        e.setLoadRate(dto.loadRate());
        e.setPue(dto.pue());
        e.setCarbon(dto.carbon());
        e.setTenantId(ctx.tenantId());
        e.setCreateBy(ctx.userId());
        e.setCreateTime(LocalDateTime.now());
        DcimEnergyMetric saved = energyRepository.save(e);
        logWriter.audit(ctx, "fe_dcim_energy_metric", saved.getId(), "ADD", Map.of(), Map.of());
        return DcimAssembler.energy(saved);
    }
    public DcimEnergyMetricVO energyUpdate(AssetContext ctx, String id, DcimEnergyMetricSaveDTO dto) {
        DcimEnergyMetric e = requireEnergy(ctx, id);
        e.setStatDate(dto.statDate());
        e.setRackId(dto.rackId());
        e.setLoadRate(dto.loadRate());
        e.setPue(dto.pue());
        e.setCarbon(dto.carbon());
        e.setUpdateBy(ctx.userId());
        e.setUpdateTime(LocalDateTime.now());
        DcimEnergyMetric saved = energyRepository.save(e);
        logWriter.audit(ctx, "fe_dcim_energy_metric", saved.getId(), "EDIT", Map.of(), Map.of());
        return DcimAssembler.energy(saved);
    }
    public void energyRemove(AssetContext ctx, String id) {
        DcimEnergyMetric e = requireEnergy(ctx, id);
        logWriter.audit(ctx, "fe_dcim_energy_metric", e.getId(), "REMOVE", Map.of(), Map.of());
        e.setDelFlag("1");
        e.setUpdateBy(ctx.userId());
        e.setUpdateTime(LocalDateTime.now());
        energyRepository.save(e);
    }
    public DcimEnergyMetricVO energyGet(AssetContext ctx, String id) {
        return DcimAssembler.energy(requireEnergy(ctx, id));
    }
    private DcimEnergyMetric requireEnergy(AssetContext ctx, String id) {
        return energyRepository.findById(ctx.tenantId(), AssetIds.parse(id))
                .orElseThrow(() -> new ServiceException("[ASSET_002] 记录不存在"));
    }
    // ---------- DCIM 变更单 ----------
    public PageResult<DcimChangeOrderVO> changePage(AssetContext ctx, int pageNum, int pageSize, DcimQuery query) {
        return F0Page.map(changeRepository.selectPage(ctx.tenantId(), pageNum, F0Policies.checkPageSize(pageSize), query),
                DcimAssembler::change);
    }
    public DcimChangeOrderVO changeCreate(AssetContext ctx, DcimChangeOrderSaveDTO dto) {
        DcimChangeOrder e = new DcimChangeOrder();
        e.setChangeNo(dto.changeNo());
        e.setType(dto.type());
        e.setDeviceId(dto.deviceId());
        e.setPlanTime(dto.planTime());
        e.setStatus(dto.status());
        e.setBpmnInstanceId(dto.bpmnInstanceId());
        e.setApprover(dto.approver());
        e.setRiskLevel(dto.riskLevel());
        e.setTenantId(ctx.tenantId());
        e.setCreateBy(ctx.userId());
        e.setCreateTime(LocalDateTime.now());
        DcimChangeOrder saved = changeRepository.save(e);
        logWriter.audit(ctx, "fe_dcim_change_order", saved.getId(), "ADD", Map.of(), Map.of());
        return DcimAssembler.change(saved);
    }
    public DcimChangeOrderVO changeUpdate(AssetContext ctx, String id, DcimChangeOrderSaveDTO dto) {
        DcimChangeOrder e = requireChange(ctx, id);
        e.setChangeNo(dto.changeNo());
        e.setType(dto.type());
        e.setDeviceId(dto.deviceId());
        e.setPlanTime(dto.planTime());
        e.setStatus(dto.status());
        e.setBpmnInstanceId(dto.bpmnInstanceId());
        e.setApprover(dto.approver());
        e.setRiskLevel(dto.riskLevel());
        e.setUpdateBy(ctx.userId());
        e.setUpdateTime(LocalDateTime.now());
        DcimChangeOrder saved = changeRepository.save(e);
        logWriter.audit(ctx, "fe_dcim_change_order", saved.getId(), "EDIT", Map.of(), Map.of());
        return DcimAssembler.change(saved);
    }
    public void changeRemove(AssetContext ctx, String id) {
        DcimChangeOrder e = requireChange(ctx, id);
        logWriter.audit(ctx, "fe_dcim_change_order", e.getId(), "REMOVE", Map.of(), Map.of());
        e.setDelFlag("1");
        e.setUpdateBy(ctx.userId());
        e.setUpdateTime(LocalDateTime.now());
        changeRepository.save(e);
    }
    public DcimChangeOrderVO changeGet(AssetContext ctx, String id) {
        return DcimAssembler.change(requireChange(ctx, id));
    }
    private DcimChangeOrder requireChange(AssetContext ctx, String id) {
        return changeRepository.findById(ctx.tenantId(), AssetIds.parse(id))
                .orElseThrow(() -> new ServiceException("[ASSET_002] 记录不存在"));
    }
    // ---------- DCIM 带外命令台账 ----------
    public PageResult<DcimOobTaskVO> oobPage(AssetContext ctx, int pageNum, int pageSize, DcimQuery query) {
        return F0Page.map(oobRepository.selectPage(ctx.tenantId(), pageNum, F0Policies.checkPageSize(pageSize), query),
                DcimAssembler::oob);
    }
    public DcimOobTaskVO oobCreate(AssetContext ctx, DcimOobTaskSaveDTO dto) {
        DcimOobTask e = new DcimOobTask();
        e.setTaskNo(dto.taskNo());
        e.setDeviceId(dto.deviceId());
        e.setCommand(dto.command());
        e.setStatus(dto.status());
        e.setOperator(dto.operator());
        e.setGatewayStatus(dto.gatewayStatus());
        e.setExecResult(dto.execResult());
        e.setTenantId(ctx.tenantId());
        e.setCreateBy(ctx.userId());
        e.setCreateTime(LocalDateTime.now());
        DcimOobTask saved = oobRepository.save(e);
        logWriter.audit(ctx, "fe_dcim_out_of_band_task", saved.getId(), "ADD", Map.of(), Map.of());
        return DcimAssembler.oob(saved);
    }
    public DcimOobTaskVO oobUpdate(AssetContext ctx, String id, DcimOobTaskSaveDTO dto) {
        DcimOobTask e = requireOob(ctx, id);
        e.setTaskNo(dto.taskNo());
        e.setDeviceId(dto.deviceId());
        e.setCommand(dto.command());
        e.setStatus(dto.status());
        e.setOperator(dto.operator());
        e.setGatewayStatus(dto.gatewayStatus());
        e.setExecResult(dto.execResult());
        e.setUpdateBy(ctx.userId());
        e.setUpdateTime(LocalDateTime.now());
        DcimOobTask saved = oobRepository.save(e);
        logWriter.audit(ctx, "fe_dcim_out_of_band_task", saved.getId(), "EDIT", Map.of(), Map.of());
        return DcimAssembler.oob(saved);
    }
    public void oobRemove(AssetContext ctx, String id) {
        DcimOobTask e = requireOob(ctx, id);
        logWriter.audit(ctx, "fe_dcim_out_of_band_task", e.getId(), "REMOVE", Map.of(), Map.of());
        e.setDelFlag("1");
        e.setUpdateBy(ctx.userId());
        e.setUpdateTime(LocalDateTime.now());
        oobRepository.save(e);
    }
    public DcimOobTaskVO oobGet(AssetContext ctx, String id) {
        return DcimAssembler.oob(requireOob(ctx, id));
    }
    private DcimOobTask requireOob(AssetContext ctx, String id) {
        return oobRepository.findById(ctx.tenantId(), AssetIds.parse(id))
                .orElseThrow(() -> new ServiceException("[ASSET_002] 记录不存在"));
    }
    // ---------- DCIM 值班排班 ----------
    public PageResult<DcimDutyRosterVO> dutyPage(AssetContext ctx, int pageNum, int pageSize, DcimQuery query) {
        return F0Page.map(dutyRepository.selectPage(ctx.tenantId(), pageNum, F0Policies.checkPageSize(pageSize), query),
                DcimAssembler::duty);
    }
    public DcimDutyRosterVO dutyCreate(AssetContext ctx, DcimDutyRosterSaveDTO dto) {
        DcimDutyRoster e = new DcimDutyRoster();
        e.setDutyDate(dto.dutyDate());
        e.setShift(dto.shift());
        e.setOperator(dto.operator());
        e.setBackupOperator(dto.backupOperator());
        e.setTenantId(ctx.tenantId());
        e.setCreateBy(ctx.userId());
        e.setCreateTime(LocalDateTime.now());
        DcimDutyRoster saved = dutyRepository.save(e);
        logWriter.audit(ctx, "fe_dcim_duty_roster", saved.getId(), "ADD", Map.of(), Map.of());
        return DcimAssembler.duty(saved);
    }
    public DcimDutyRosterVO dutyUpdate(AssetContext ctx, String id, DcimDutyRosterSaveDTO dto) {
        DcimDutyRoster e = requireDuty(ctx, id);
        e.setDutyDate(dto.dutyDate());
        e.setShift(dto.shift());
        e.setOperator(dto.operator());
        e.setBackupOperator(dto.backupOperator());
        e.setUpdateBy(ctx.userId());
        e.setUpdateTime(LocalDateTime.now());
        DcimDutyRoster saved = dutyRepository.save(e);
        logWriter.audit(ctx, "fe_dcim_duty_roster", saved.getId(), "EDIT", Map.of(), Map.of());
        return DcimAssembler.duty(saved);
    }
    public void dutyRemove(AssetContext ctx, String id) {
        DcimDutyRoster e = requireDuty(ctx, id);
        logWriter.audit(ctx, "fe_dcim_duty_roster", e.getId(), "REMOVE", Map.of(), Map.of());
        e.setDelFlag("1");
        e.setUpdateBy(ctx.userId());
        e.setUpdateTime(LocalDateTime.now());
        dutyRepository.save(e);
    }
    public DcimDutyRosterVO dutyGet(AssetContext ctx, String id) {
        return DcimAssembler.duty(requireDuty(ctx, id));
    }
    private DcimDutyRoster requireDuty(AssetContext ctx, String id) {
        return dutyRepository.findById(ctx.tenantId(), AssetIds.parse(id))
                .orElseThrow(() -> new ServiceException("[ASSET_002] 记录不存在"));
    }
    // ---------- DCIM 数据权限范围 ----------
    public PageResult<DcimDataPermissionVO> permissionPage(AssetContext ctx, int pageNum, int pageSize, DcimQuery query) {
        return F0Page.map(permissionRepository.selectPage(ctx.tenantId(), pageNum, F0Policies.checkPageSize(pageSize), query),
                DcimAssembler::permission);
    }
    public DcimDataPermissionVO permissionCreate(AssetContext ctx, DcimDataPermissionSaveDTO dto) {
        DcimDataPermission e = new DcimDataPermission();
        e.setRole(dto.role());
        e.setScope(dto.scope());
        e.setAllowedLocations(dto.allowedLocations());
        e.setAllowedTenants(dto.allowedTenants());
        e.setTenantId(ctx.tenantId());
        e.setCreateBy(ctx.userId());
        e.setCreateTime(LocalDateTime.now());
        DcimDataPermission saved = permissionRepository.save(e);
        logWriter.audit(ctx, "fe_dcim_data_permission", saved.getId(), "ADD", Map.of(), Map.of());
        return DcimAssembler.permission(saved);
    }
    public DcimDataPermissionVO permissionUpdate(AssetContext ctx, String id, DcimDataPermissionSaveDTO dto) {
        DcimDataPermission e = requirePermission(ctx, id);
        e.setRole(dto.role());
        e.setScope(dto.scope());
        e.setAllowedLocations(dto.allowedLocations());
        e.setAllowedTenants(dto.allowedTenants());
        e.setUpdateBy(ctx.userId());
        e.setUpdateTime(LocalDateTime.now());
        DcimDataPermission saved = permissionRepository.save(e);
        logWriter.audit(ctx, "fe_dcim_data_permission", saved.getId(), "EDIT", Map.of(), Map.of());
        return DcimAssembler.permission(saved);
    }
    public void permissionRemove(AssetContext ctx, String id) {
        DcimDataPermission e = requirePermission(ctx, id);
        logWriter.audit(ctx, "fe_dcim_data_permission", e.getId(), "REMOVE", Map.of(), Map.of());
        e.setDelFlag("1");
        e.setUpdateBy(ctx.userId());
        e.setUpdateTime(LocalDateTime.now());
        permissionRepository.save(e);
    }
    public DcimDataPermissionVO permissionGet(AssetContext ctx, String id) {
        return DcimAssembler.permission(requirePermission(ctx, id));
    }
    private DcimDataPermission requirePermission(AssetContext ctx, String id) {
        return permissionRepository.findById(ctx.tenantId(), AssetIds.parse(id))
                .orElseThrow(() -> new ServiceException("[ASSET_002] 记录不存在"));
    }
    // ---------- DCIM 双人复核 ----------
    public PageResult<DcimDualControlVO> dualPage(AssetContext ctx, int pageNum, int pageSize, DcimQuery query) {
        return F0Page.map(dualRepository.selectPage(ctx.tenantId(), pageNum, F0Policies.checkPageSize(pageSize), query),
                DcimAssembler::dual);
    }
    public DcimDualControlVO dualCreate(AssetContext ctx, DcimDualControlSaveDTO dto) {
        DcimDualControl e = new DcimDualControl();
        e.setOperation(dto.operation());
        e.setOperator(dto.operator());
        e.setReviewer(dto.reviewer());
        e.setStatus(dto.status());
        e.setRiskLevel(dto.riskLevel());
        e.setReviewRemark(dto.reviewRemark());
        e.setTenantId(ctx.tenantId());
        e.setCreateBy(ctx.userId());
        e.setCreateTime(LocalDateTime.now());
        DcimDualControl saved = dualRepository.save(e);
        logWriter.audit(ctx, "fe_dcim_dual_control", saved.getId(), "ADD", Map.of(), Map.of());
        return DcimAssembler.dual(saved);
    }
    public DcimDualControlVO dualUpdate(AssetContext ctx, String id, DcimDualControlSaveDTO dto) {
        DcimDualControl e = requireDual(ctx, id);
        e.setOperation(dto.operation());
        e.setOperator(dto.operator());
        e.setReviewer(dto.reviewer());
        e.setStatus(dto.status());
        e.setRiskLevel(dto.riskLevel());
        e.setReviewRemark(dto.reviewRemark());
        e.setUpdateBy(ctx.userId());
        e.setUpdateTime(LocalDateTime.now());
        DcimDualControl saved = dualRepository.save(e);
        logWriter.audit(ctx, "fe_dcim_dual_control", saved.getId(), "EDIT", Map.of(), Map.of());
        return DcimAssembler.dual(saved);
    }
    public void dualRemove(AssetContext ctx, String id) {
        DcimDualControl e = requireDual(ctx, id);
        logWriter.audit(ctx, "fe_dcim_dual_control", e.getId(), "REMOVE", Map.of(), Map.of());
        e.setDelFlag("1");
        e.setUpdateBy(ctx.userId());
        e.setUpdateTime(LocalDateTime.now());
        dualRepository.save(e);
    }
    public DcimDualControlVO dualGet(AssetContext ctx, String id) {
        return DcimAssembler.dual(requireDual(ctx, id));
    }
    private DcimDualControl requireDual(AssetContext ctx, String id) {
        return dualRepository.findById(ctx.tenantId(), AssetIds.parse(id))
                .orElseThrow(() -> new ServiceException("[ASSET_002] 记录不存在"));
    }
    // ---------- DCIM 访客预约 ----------
    public PageResult<DcimVisitorBookingVO> visitorPage(AssetContext ctx, int pageNum, int pageSize, DcimQuery query) {
        return F0Page.map(visitorRepository.selectPage(ctx.tenantId(), pageNum, F0Policies.checkPageSize(pageSize), query),
                DcimAssembler::visitor);
    }
    public DcimVisitorBookingVO visitorCreate(AssetContext ctx, DcimVisitorBookingSaveDTO dto) {
        DcimVisitorBooking e = new DcimVisitorBooking();
        e.setVisitorNo(dto.visitorNo());
        e.setName(dto.name());
        e.setCompany(dto.company());
        e.setVisitTime(dto.visitTime());
        e.setEscort(dto.escort());
        e.setApprovalStatus(dto.approvalStatus());
        e.setAccessStatus(dto.accessStatus());
        e.setTenantId(ctx.tenantId());
        e.setCreateBy(ctx.userId());
        e.setCreateTime(LocalDateTime.now());
        DcimVisitorBooking saved = visitorRepository.save(e);
        logWriter.audit(ctx, "fe_dcim_visitor_booking", saved.getId(), "ADD", Map.of(), Map.of());
        return DcimAssembler.visitor(saved);
    }
    public DcimVisitorBookingVO visitorUpdate(AssetContext ctx, String id, DcimVisitorBookingSaveDTO dto) {
        DcimVisitorBooking e = requireVisitor(ctx, id);
        e.setVisitorNo(dto.visitorNo());
        e.setName(dto.name());
        e.setCompany(dto.company());
        e.setVisitTime(dto.visitTime());
        e.setEscort(dto.escort());
        e.setApprovalStatus(dto.approvalStatus());
        e.setAccessStatus(dto.accessStatus());
        e.setUpdateBy(ctx.userId());
        e.setUpdateTime(LocalDateTime.now());
        DcimVisitorBooking saved = visitorRepository.save(e);
        logWriter.audit(ctx, "fe_dcim_visitor_booking", saved.getId(), "EDIT", Map.of(), Map.of());
        return DcimAssembler.visitor(saved);
    }
    public void visitorRemove(AssetContext ctx, String id) {
        DcimVisitorBooking e = requireVisitor(ctx, id);
        logWriter.audit(ctx, "fe_dcim_visitor_booking", e.getId(), "REMOVE", Map.of(), Map.of());
        e.setDelFlag("1");
        e.setUpdateBy(ctx.userId());
        e.setUpdateTime(LocalDateTime.now());
        visitorRepository.save(e);
    }
    public DcimVisitorBookingVO visitorGet(AssetContext ctx, String id) {
        return DcimAssembler.visitor(requireVisitor(ctx, id));
    }
    private DcimVisitorBooking requireVisitor(AssetContext ctx, String id) {
        return visitorRepository.findById(ctx.tenantId(), AssetIds.parse(id))
                .orElseThrow(() -> new ServiceException("[ASSET_002] 记录不存在"));
    }
    // ---------- DCIM 自动发现任务 ----------
    public PageResult<DcimDiscoveryTaskVO> discoveryPage(AssetContext ctx, int pageNum, int pageSize, DcimQuery query) {
        return F0Page.map(discoveryRepository.selectPage(ctx.tenantId(), pageNum, F0Policies.checkPageSize(pageSize), query),
                DcimAssembler::discovery);
    }
    public DcimDiscoveryTaskVO discoveryCreate(AssetContext ctx, DcimDiscoveryTaskSaveDTO dto) {
        DcimDiscoveryTask e = new DcimDiscoveryTask();
        e.setTaskNo(dto.taskNo());
        e.setProtocol(dto.protocol());
        e.setTargetRange(dto.targetRange());
        e.setInterval(dto.interval());
        e.setStatus(dto.status());
        e.setLastScan(dto.lastScan());
        e.setTenantId(ctx.tenantId());
        e.setCreateBy(ctx.userId());
        e.setCreateTime(LocalDateTime.now());
        DcimDiscoveryTask saved = discoveryRepository.save(e);
        logWriter.audit(ctx, "fe_dcim_discovery_task", saved.getId(), "ADD", Map.of(), Map.of());
        return DcimAssembler.discovery(saved);
    }
    public DcimDiscoveryTaskVO discoveryUpdate(AssetContext ctx, String id, DcimDiscoveryTaskSaveDTO dto) {
        DcimDiscoveryTask e = requireDiscovery(ctx, id);
        e.setTaskNo(dto.taskNo());
        e.setProtocol(dto.protocol());
        e.setTargetRange(dto.targetRange());
        e.setInterval(dto.interval());
        e.setStatus(dto.status());
        e.setLastScan(dto.lastScan());
        e.setUpdateBy(ctx.userId());
        e.setUpdateTime(LocalDateTime.now());
        DcimDiscoveryTask saved = discoveryRepository.save(e);
        logWriter.audit(ctx, "fe_dcim_discovery_task", saved.getId(), "EDIT", Map.of(), Map.of());
        return DcimAssembler.discovery(saved);
    }
    public void discoveryRemove(AssetContext ctx, String id) {
        DcimDiscoveryTask e = requireDiscovery(ctx, id);
        logWriter.audit(ctx, "fe_dcim_discovery_task", e.getId(), "REMOVE", Map.of(), Map.of());
        e.setDelFlag("1");
        e.setUpdateBy(ctx.userId());
        e.setUpdateTime(LocalDateTime.now());
        discoveryRepository.save(e);
    }
    public DcimDiscoveryTaskVO discoveryGet(AssetContext ctx, String id) {
        return DcimAssembler.discovery(requireDiscovery(ctx, id));
    }
    private DcimDiscoveryTask requireDiscovery(AssetContext ctx, String id) {
        return discoveryRepository.findById(ctx.tenantId(), AssetIds.parse(id))
                .orElseThrow(() -> new ServiceException("[ASSET_002] 记录不存在"));
    }
    // ---------- DCIM 发现差异确认 ----------
    public PageResult<DcimDiscoveryDiffVO> diffPage(AssetContext ctx, int pageNum, int pageSize, DcimQuery query) {
        return F0Page.map(diffRepository.selectPage(ctx.tenantId(), pageNum, F0Policies.checkPageSize(pageSize), query),
                DcimAssembler::diff);
    }
    public DcimDiscoveryDiffVO diffCreate(AssetContext ctx, DcimDiscoveryDiffSaveDTO dto) {
        DcimDiscoveryDiff e = new DcimDiscoveryDiff();
        e.setTaskId(dto.taskId());
        e.setDeviceId(dto.deviceId());
        e.setDiffType(dto.diffType());
        e.setDetail(dto.detail());
        e.setConfirmed(dto.confirmed());
        e.setTenantId(ctx.tenantId());
        e.setCreateBy(ctx.userId());
        e.setCreateTime(LocalDateTime.now());
        DcimDiscoveryDiff saved = diffRepository.save(e);
        logWriter.audit(ctx, "fe_dcim_discovery_diff", saved.getId(), "ADD", Map.of(), Map.of());
        return DcimAssembler.diff(saved);
    }
    public DcimDiscoveryDiffVO diffUpdate(AssetContext ctx, String id, DcimDiscoveryDiffSaveDTO dto) {
        DcimDiscoveryDiff e = requireDiff(ctx, id);
        e.setTaskId(dto.taskId());
        e.setDeviceId(dto.deviceId());
        e.setDiffType(dto.diffType());
        e.setDetail(dto.detail());
        e.setConfirmed(dto.confirmed());
        e.setUpdateBy(ctx.userId());
        e.setUpdateTime(LocalDateTime.now());
        DcimDiscoveryDiff saved = diffRepository.save(e);
        logWriter.audit(ctx, "fe_dcim_discovery_diff", saved.getId(), "EDIT", Map.of(), Map.of());
        return DcimAssembler.diff(saved);
    }
    public void diffRemove(AssetContext ctx, String id) {
        DcimDiscoveryDiff e = requireDiff(ctx, id);
        logWriter.audit(ctx, "fe_dcim_discovery_diff", e.getId(), "REMOVE", Map.of(), Map.of());
        e.setDelFlag("1");
        e.setUpdateBy(ctx.userId());
        e.setUpdateTime(LocalDateTime.now());
        diffRepository.save(e);
    }
    public DcimDiscoveryDiffVO diffGet(AssetContext ctx, String id) {
        return DcimAssembler.diff(requireDiff(ctx, id));
    }
    private DcimDiscoveryDiff requireDiff(AssetContext ctx, String id) {
        return diffRepository.findById(ctx.tenantId(), AssetIds.parse(id))
                .orElseThrow(() -> new ServiceException("[ASSET_002] 记录不存在"));
    }
    // ---------- DCIM 报表与大屏 ----------
    public PageResult<DcimReportVO> reportPage(AssetContext ctx, int pageNum, int pageSize, DcimQuery query) {
        return F0Page.map(reportRepository.selectPage(ctx.tenantId(), pageNum, F0Policies.checkPageSize(pageSize), query),
                DcimAssembler::report);
    }
    public DcimReportVO reportCreate(AssetContext ctx, DcimReportSaveDTO dto) {
        DcimReport e = new DcimReport();
        e.setReportType(dto.reportType());
        e.setName(dto.name());
        e.setGeneratedAt(dto.generatedAt());
        e.setSummary(dto.summary());
        e.setTenantId(ctx.tenantId());
        e.setCreateBy(ctx.userId());
        e.setCreateTime(LocalDateTime.now());
        DcimReport saved = reportRepository.save(e);
        logWriter.audit(ctx, "fe_dcim_report", saved.getId(), "ADD", Map.of(), Map.of());
        return DcimAssembler.report(saved);
    }
    public DcimReportVO reportUpdate(AssetContext ctx, String id, DcimReportSaveDTO dto) {
        DcimReport e = requireReport(ctx, id);
        e.setReportType(dto.reportType());
        e.setName(dto.name());
        e.setGeneratedAt(dto.generatedAt());
        e.setSummary(dto.summary());
        e.setUpdateBy(ctx.userId());
        e.setUpdateTime(LocalDateTime.now());
        DcimReport saved = reportRepository.save(e);
        logWriter.audit(ctx, "fe_dcim_report", saved.getId(), "EDIT", Map.of(), Map.of());
        return DcimAssembler.report(saved);
    }
    public void reportRemove(AssetContext ctx, String id) {
        DcimReport e = requireReport(ctx, id);
        logWriter.audit(ctx, "fe_dcim_report", e.getId(), "REMOVE", Map.of(), Map.of());
        e.setDelFlag("1");
        e.setUpdateBy(ctx.userId());
        e.setUpdateTime(LocalDateTime.now());
        reportRepository.save(e);
    }
    public DcimReportVO reportGet(AssetContext ctx, String id) {
        return DcimAssembler.report(requireReport(ctx, id));
    }
    private DcimReport requireReport(AssetContext ctx, String id) {
        return reportRepository.findById(ctx.tenantId(), AssetIds.parse(id))
                .orElseThrow(() -> new ServiceException("[ASSET_002] 记录不存在"));
    }
    // ---------- 业务动作 ----------

    /** 设备状态流转：主记录改状态并追加生命周期流水，两步同事务。 */
    public DcimDeviceExtVO deviceTransition(AssetContext ctx, String id, TransitionDTO dto) {
        DcimDeviceExt dev = requireDevice(ctx, id);
        String from = dev.getStatus();
        dev.setStatus(dto.toStatus());
        dev.setUpdateBy(ctx.userId());
        dev.setUpdateTime(LocalDateTime.now());
        DcimDeviceExt saved = deviceRepository.save(dev);
        DcimLifecycleEvent ev = new DcimLifecycleEvent();
        ev.setDeviceId(saved.getId());
        ev.setFromStatus(from);
        ev.setToStatus(dto.toStatus());
        ev.setOperator(String.valueOf(ctx.userId()));
        ev.setReason(dto.reason());
        ev.setEventTime(LocalDateTime.now());
        appendLifecycle(ctx, ev);
        logWriter.audit(ctx, "fe_dcim_device_ext", saved.getId(), EventType.DCIM_DEVICE_TRANSITION.code(),
                Map.of("fromStatus", String.valueOf(from)), Map.of("toStatus", String.valueOf(dto.toStatus())));
        return DcimAssembler.device(saved);
    }

    public DcimAlertEventVO alertConfirm(AssetContext ctx, String id) {
        DcimAlertEvent e = requireAlert(ctx, id);
        e.setStatus("已确认");
        e.setConfirmBy(String.valueOf(ctx.userId()));
        e.setConfirmTime(LocalDateTime.now());
        e.setUpdateBy(ctx.userId());
        e.setUpdateTime(LocalDateTime.now());
        DcimAlertEvent saved = alertRepository.save(e);
        logWriter.audit(ctx, "fe_dcim_alert_event", saved.getId(), EventType.DCIM_ALERT_CONFIRMED.code(),
                Map.of(), Map.of("status", "已确认"));
        return DcimAssembler.alert(saved);
    }

    public DcimAlertEventVO alertAssign(AssetContext ctx, String id, AssignDTO dto) {
        DcimAlertEvent e = requireAlert(ctx, id);
        e.setStatus("已派单");
        e.setAssignee(dto.assignee());
        e.setUpdateBy(ctx.userId());
        e.setUpdateTime(LocalDateTime.now());
        DcimAlertEvent saved = alertRepository.save(e);
        logWriter.audit(ctx, "fe_dcim_alert_event", saved.getId(), EventType.DCIM_ALERT_ASSIGNED.code(),
                Map.of(), Map.of("assignee", String.valueOf(dto.assignee())));
        return DcimAssembler.alert(saved);
    }

    public DcimAlertEventVO alertClose(AssetContext ctx, String id, CloseDTO dto) {
        DcimAlertEvent e = requireAlert(ctx, id);
        e.setStatus("已关闭");
        e.setCloseRemark(dto.closeRemark());
        e.setCloseTime(LocalDateTime.now());
        e.setUpdateBy(ctx.userId());
        e.setUpdateTime(LocalDateTime.now());
        DcimAlertEvent saved = alertRepository.save(e);
        logWriter.audit(ctx, "fe_dcim_alert_event", saved.getId(), EventType.DCIM_ALERT_CLOSED.code(),
                Map.of(), Map.of("status", "已关闭"));
        return DcimAssembler.alert(saved);
    }

    public DcimChangeOrderVO changeSubmit(AssetContext ctx, String id, SubmitDTO dto) {
        DcimChangeOrder e = requireChange(ctx, id);
        e.setStatus("审批中");
        e.setBpmnInstanceId(dto.bpmnInstanceId());
        e.setUpdateBy(ctx.userId());
        e.setUpdateTime(LocalDateTime.now());
        DcimChangeOrder saved = changeRepository.save(e);
        logWriter.audit(ctx, "fe_dcim_change_order", saved.getId(), EventType.DCIM_CHANGE_SUBMITTED.code(),
                Map.of(), Map.of("bpmnInstanceId", String.valueOf(dto.bpmnInstanceId())));
        return DcimAssembler.change(saved);
    }

    public DcimOobTaskVO oobExecute(AssetContext ctx, String id, ExecuteDTO dto) {
        DcimOobTask e = requireOob(ctx, id);
        e.setStatus("待接入网关");
        e.setExecResult(dto.execResult());
        e.setUpdateBy(ctx.userId());
        e.setUpdateTime(LocalDateTime.now());
        DcimOobTask saved = oobRepository.save(e);
        logWriter.audit(ctx, "fe_dcim_out_of_band_task", saved.getId(), EventType.DCIM_OOB_EXECUTED.code(),
                Map.of(), Map.of("status", "待接入网关"));
        return DcimAssembler.oob(saved);
    }

    public DcimDualControlVO dualReview(AssetContext ctx, String id, ReviewDTO dto) {
        DcimDualControl e = requireDual(ctx, id);
        e.setStatus(dto.status());
        e.setReviewer(dto.reviewer());
        e.setReviewRemark(dto.reviewRemark());
        e.setUpdateBy(ctx.userId());
        e.setUpdateTime(LocalDateTime.now());
        DcimDualControl saved = dualRepository.save(e);
        logWriter.audit(ctx, "fe_dcim_dual_control", saved.getId(), EventType.DCIM_DUAL_REVIEWED.code(),
                Map.of(), Map.of("status", String.valueOf(dto.status())));
        return DcimAssembler.dual(saved);
    }

    public DcimVisitorBookingVO visitorApprove(AssetContext ctx, String id, ApproveDTO dto) {
        DcimVisitorBooking e = requireVisitor(ctx, id);
        e.setApprovalStatus(dto.approvalStatus());
        e.setUpdateBy(ctx.userId());
        e.setUpdateTime(LocalDateTime.now());
        DcimVisitorBooking saved = visitorRepository.save(e);
        logWriter.audit(ctx, "fe_dcim_visitor_booking", saved.getId(), EventType.DCIM_VISITOR_APPROVED.code(),
                Map.of(), Map.of("approvalStatus", String.valueOf(dto.approvalStatus())));
        return DcimAssembler.visitor(saved);
    }

    public DcimVisitorBookingVO visitorAccess(AssetContext ctx, String id, AccessDTO dto) {
        DcimVisitorBooking e = requireVisitor(ctx, id);
        e.setAccessStatus(dto.accessStatus());
        e.setUpdateBy(ctx.userId());
        e.setUpdateTime(LocalDateTime.now());
        DcimVisitorBooking saved = visitorRepository.save(e);
        logWriter.audit(ctx, "fe_dcim_visitor_booking", saved.getId(), EventType.DCIM_VISITOR_ACCESS.code(),
                Map.of(), Map.of("accessStatus", String.valueOf(dto.accessStatus())));
        return DcimAssembler.visitor(saved);
    }

    public DcimDiscoveryDiffVO diffConfirm(AssetContext ctx, String id, DiffConfirmDTO dto) {
        DcimDiscoveryDiff e = requireDiff(ctx, id);
        e.setConfirmed(dto.confirmed());
        e.setUpdateBy(ctx.userId());
        e.setUpdateTime(LocalDateTime.now());
        DcimDiscoveryDiff saved = diffRepository.save(e);
        logWriter.audit(ctx, "fe_dcim_discovery_diff", saved.getId(), EventType.DCIM_DISCOVERY_CONFIRMED.code(),
                Map.of(), Map.of("confirmed", String.valueOf(dto.confirmed())));
        return DcimAssembler.diff(saved);
    }

    /** 大屏汇总：各域计数在应用层聚合，明细不重复采集。 */
    public DcimSummaryVO reportSummary(AssetContext ctx) {
        List<DcimAlertEvent> alerts = alertRepository.findAll(ctx.tenantId());
        List<DcimEnergyMetric> energies = energyRepository.findAll(ctx.tenantId());
        DcimSummaryVO vo = new DcimSummaryVO();
        vo.setDeviceCount(deviceRepository.findAll(ctx.tenantId()).size());
        vo.setAlertOpenCount(alerts.stream().filter(a -> !"已关闭".equals(a.getStatus())).count());
        vo.setAlertClosedCount(alerts.stream().filter(a -> "已关闭".equals(a.getStatus())).count());
        vo.setRackCount(rackCapRepository.findAll(ctx.tenantId()).size());
        vo.setMonitorCount(monitorRepository.findAll(ctx.tenantId()).size());
        vo.setPue(energies.stream().filter(e1 -> e1.getPue() != null)
                .map(e1 -> e1.getPue().toPlainString()).findFirst().orElse(null));
        return vo;
    }

    // ---------- DCIM 机房图纸文档 ----------
    public DcimFloorplanVO floorplanGet(AssetContext ctx, String drawingName) {
        return floorplanRepository.findByName(ctx.tenantId(), drawingName)
                .map(DcimAssembler::floorplan)
                .orElse(null);
    }

    public DcimFloorplanVO floorplanSave(AssetContext ctx, DcimFloorplanSaveDTO dto) {
        String name = dto.drawingName() == null || dto.drawingName().isBlank() ? "default" : dto.drawingName().trim();
        String doc = dto.docJson() == null ? "" : dto.docJson();
        if (doc.length() > 2_000_000) {
            throw new ServiceException("[ASSET_006] 图纸文档过大，请精简图元后重试");
        }
        DcimFloorplan e = floorplanRepository.findByName(ctx.tenantId(), name).orElse(new DcimFloorplan());
        e.setDrawingName(name);
        e.setSiteName(dto.siteName());
        e.setDocJson(doc);
        e.setRevision(dto.revision() == null ? e.getRevision() : dto.revision());
        e.setTenantId(ctx.tenantId());
        if (e.getId() == null) {
            e.setCreateBy(ctx.userId());
            e.setCreateTime(LocalDateTime.now());
        } else {
            e.setUpdateBy(ctx.userId());
            e.setUpdateTime(LocalDateTime.now());
        }
        DcimFloorplan saved = floorplanRepository.save(e);
        logWriter.audit(ctx, "fe_dcim_floorplan", saved.getId(), "SAVE", Map.of(), Map.of("drawingName", name));
        return DcimAssembler.floorplan(saved);
    }

}