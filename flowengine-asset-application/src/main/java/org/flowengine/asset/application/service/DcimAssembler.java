package org.flowengine.asset.application.service;

import org.flowengine.asset.application.vo.*;
import org.flowengine.asset.domain.model.entity.*;

/** DCIM 出参组装。为什么集中：ID 与日期统一转字符串，口径与 F0/F1 一致。 */
public final class DcimAssembler {

    private DcimAssembler() {
    }

    private static String str(Object value) {
        return F0Assembler.str(value);
    }

    private static String date(Object value) {
        return value == null ? null : value.toString();
    }

    public static DcimCategoryVO category(DcimCategory e) {
        DcimCategoryVO v = new DcimCategoryVO();
        v.setId(str(e.getId()));
        v.setDelFlag(e.getDelFlag());
        v.setRevision(e.getRevision());
        v.setCategoryCode(e.getCategoryCode());
        v.setCategoryName(e.getCategoryName());
        v.setUDefault(e.getUDefault());
        v.setPowerDefaultKw(e.getPowerDefaultKw());
        v.setRemark(e.getRemark());
        return v;
    }

    public static DcimSpaceNodeVO space(DcimSpaceNode e) {
        DcimSpaceNodeVO v = new DcimSpaceNodeVO();
        v.setId(str(e.getId()));
        v.setDelFlag(e.getDelFlag());
        v.setRevision(e.getRevision());
        v.setNodeName(e.getNodeName());
        v.setNodeType(e.getNodeType());
        v.setParentId(str(e.getParentId()));
        v.setRackId(str(e.getRackId()));
        v.setRemark(e.getRemark());
        return v;
    }

    public static DcimDeviceExtVO device(DcimDeviceExt e) {
        DcimDeviceExtVO v = new DcimDeviceExtVO();
        v.setId(str(e.getId()));
        v.setDelFlag(e.getDelFlag());
        v.setRevision(e.getRevision());
        v.setAssetId(str(e.getAssetId()));
        v.setCode(e.getCode());
        v.setName(e.getName());
        v.setCategory(e.getCategory());
        v.setCategoryCode(e.getCategoryCode());
        v.setBrand(e.getBrand());
        v.setModel(e.getModel());
        v.setSerialNo(e.getSerialNo());
        v.setMgmtIp(e.getMgmtIp());
        v.setBmcIp(e.getBmcIp());
        v.setBusinessSystem(e.getBusinessSystem());
        v.setDepartment(e.getDepartment());
        v.setStatus(e.getStatus());
        v.setOwner(e.getOwner());
        v.setLocation(e.getLocation());
        v.setRackId(str(e.getRackId()));
        v.setUStart(e.getUStart());
        v.setUCount(e.getUCount());
        v.setPowerKw(e.getPowerKw());
        v.setWeightKg(e.getWeightKg());
        v.setWarrantyEnd(date(e.getWarrantyEnd()));
        v.setContractNo(e.getContractNo());
        v.setSupplier(e.getSupplier());
        v.setPurchaseDate(date(e.getPurchaseDate()));
        v.setLabelNo(e.getLabelNo());
        v.setCriticality(e.getCriticality());
        v.setMaintContractId(str(e.getMaintContractId()));
        return v;
    }

    public static DcimLifecycleEventVO lifecycle(DcimLifecycleEvent e) {
        DcimLifecycleEventVO v = new DcimLifecycleEventVO();
        v.setId(str(e.getId()));
        v.setDelFlag(e.getDelFlag());
        v.setDeviceId(str(e.getDeviceId()));
        v.setFromStatus(e.getFromStatus());
        v.setToStatus(e.getToStatus());
        v.setOperator(e.getOperator());
        v.setReason(e.getReason());
        v.setTime(date(e.getEventTime()));
        return v;
    }

    public static DcimMaintContractVO maint(DcimMaintContract e) {
        DcimMaintContractVO v = new DcimMaintContractVO();
        v.setId(str(e.getId()));
        v.setDelFlag(e.getDelFlag());
        v.setRevision(e.getRevision());
        v.setContractNo(e.getContractNo());
        v.setSupplier(e.getSupplier());
        v.setStartDate(date(e.getStartDate()));
        v.setEndDate(date(e.getEndDate()));
        v.setDeviceIds(e.getDeviceIds());
        v.setAmount(e.getAmount());
        v.setReminderDays(e.getReminderDays());
        v.setStatus(e.getStatus());
        return v;
    }

    public static DcimRackCapVO rackCap(DcimRackCap e) {
        DcimRackCapVO v = new DcimRackCapVO();
        v.setId(str(e.getId()));
        v.setDelFlag(e.getDelFlag());
        v.setRevision(e.getRevision());
        v.setRackCode(e.getRackCode());
        v.setUTotal(e.getUTotal());
        v.setUUsed(e.getUUsed());
        v.setPowerBudgetKw(e.getPowerBudgetKw());
        v.setPowerUsedKw(e.getPowerUsedKw());
        v.setWeightLimitKg(e.getWeightLimitKg());
        v.setWeightUsedKg(e.getWeightUsedKg());
        v.setFrontView(e.getFrontView());
        v.setRearView(e.getRearView());
        return v;
    }

    public static DcimMonitorPointVO monitor(DcimMonitorPoint e) {
        DcimMonitorPointVO v = new DcimMonitorPointVO();
        v.setId(str(e.getId()));
        v.setDelFlag(e.getDelFlag());
        v.setRevision(e.getRevision());
        v.setPointName(e.getPointName());
        v.setType(e.getType());
        v.setDeviceId(str(e.getDeviceId()));
        v.setIntegrationSource(e.getIntegrationSource());
        v.setThreshold(e.getThreshold());
        v.setStatus(e.getStatus());
        v.setValue(e.getValue());
        v.setIsDemo(e.getIsDemo());
        return v;
    }

    public static DcimAlertEventVO alert(DcimAlertEvent e) {
        DcimAlertEventVO v = new DcimAlertEventVO();
        v.setId(str(e.getId()));
        v.setDelFlag(e.getDelFlag());
        v.setRevision(e.getRevision());
        v.setAlertNo(e.getAlertNo());
        v.setPointId(str(e.getPointId()));
        v.setLevel(e.getLevel());
        v.setMessage(e.getMessage());
        v.setTriggerTime(date(e.getTriggerTime()));
        v.setStatus(e.getStatus());
        v.setAssignee(e.getAssignee());
        v.setDedupKey(e.getDedupKey());
        v.setSuppressed(e.getSuppressed());
        v.setConfirmBy(e.getConfirmBy());
        v.setConfirmTime(date(e.getConfirmTime()));
        v.setCloseRemark(e.getCloseRemark());
        v.setCloseTime(date(e.getCloseTime()));
        return v;
    }

    public static DcimEnergyMetricVO energy(DcimEnergyMetric e) {
        DcimEnergyMetricVO v = new DcimEnergyMetricVO();
        v.setId(str(e.getId()));
        v.setDelFlag(e.getDelFlag());
        v.setRevision(e.getRevision());
        v.setDate(date(e.getStatDate()));
        v.setRackId(str(e.getRackId()));
        v.setLoadRate(e.getLoadRate());
        v.setPue(e.getPue());
        v.setCarbon(e.getCarbon());
        return v;
    }

    public static DcimChangeOrderVO change(DcimChangeOrder e) {
        DcimChangeOrderVO v = new DcimChangeOrderVO();
        v.setId(str(e.getId()));
        v.setDelFlag(e.getDelFlag());
        v.setRevision(e.getRevision());
        v.setChangeNo(e.getChangeNo());
        v.setType(e.getType());
        v.setDeviceId(str(e.getDeviceId()));
        v.setPlanTime(date(e.getPlanTime()));
        v.setStatus(e.getStatus());
        v.setBpmnInstanceId(e.getBpmnInstanceId());
        v.setApprover(e.getApprover());
        v.setRiskLevel(e.getRiskLevel());
        return v;
    }

    public static DcimOobTaskVO oob(DcimOobTask e) {
        DcimOobTaskVO v = new DcimOobTaskVO();
        v.setId(str(e.getId()));
        v.setDelFlag(e.getDelFlag());
        v.setRevision(e.getRevision());
        v.setTaskNo(e.getTaskNo());
        v.setDeviceId(str(e.getDeviceId()));
        v.setCommand(e.getCommand());
        v.setStatus(e.getStatus());
        v.setOperator(e.getOperator());
        v.setGatewayStatus(e.getGatewayStatus());
        v.setExecResult(e.getExecResult());
        return v;
    }

    public static DcimDutyRosterVO duty(DcimDutyRoster e) {
        DcimDutyRosterVO v = new DcimDutyRosterVO();
        v.setId(str(e.getId()));
        v.setDelFlag(e.getDelFlag());
        v.setRevision(e.getRevision());
        v.setDate(date(e.getDutyDate()));
        v.setShift(e.getShift());
        v.setOperator(e.getOperator());
        v.setBackupOperator(e.getBackupOperator());
        return v;
    }

    public static DcimDataPermissionVO permission(DcimDataPermission e) {
        DcimDataPermissionVO v = new DcimDataPermissionVO();
        v.setId(str(e.getId()));
        v.setDelFlag(e.getDelFlag());
        v.setRevision(e.getRevision());
        v.setRole(e.getRole());
        v.setScope(e.getScope());
        v.setAllowedLocations(e.getAllowedLocations());
        v.setAllowedTenants(e.getAllowedTenants());
        return v;
    }

    public static DcimDualControlVO dual(DcimDualControl e) {
        DcimDualControlVO v = new DcimDualControlVO();
        v.setId(str(e.getId()));
        v.setDelFlag(e.getDelFlag());
        v.setRevision(e.getRevision());
        v.setOperation(e.getOperation());
        v.setOperator(e.getOperator());
        v.setReviewer(e.getReviewer());
        v.setStatus(e.getStatus());
        v.setRiskLevel(e.getRiskLevel());
        v.setReviewRemark(e.getReviewRemark());
        return v;
    }

    public static DcimVisitorBookingVO visitor(DcimVisitorBooking e) {
        DcimVisitorBookingVO v = new DcimVisitorBookingVO();
        v.setId(str(e.getId()));
        v.setDelFlag(e.getDelFlag());
        v.setRevision(e.getRevision());
        v.setVisitorNo(e.getVisitorNo());
        v.setName(e.getName());
        v.setCompany(e.getCompany());
        v.setVisitTime(date(e.getVisitTime()));
        v.setEscort(e.getEscort());
        v.setApprovalStatus(e.getApprovalStatus());
        v.setAccessStatus(e.getAccessStatus());
        return v;
    }

    public static DcimDiscoveryTaskVO discovery(DcimDiscoveryTask e) {
        DcimDiscoveryTaskVO v = new DcimDiscoveryTaskVO();
        v.setId(str(e.getId()));
        v.setDelFlag(e.getDelFlag());
        v.setRevision(e.getRevision());
        v.setTaskNo(e.getTaskNo());
        v.setProtocol(e.getProtocol());
        v.setTargetRange(e.getTargetRange());
        v.setInterval(e.getInterval());
        v.setStatus(e.getStatus());
        v.setLastScan(date(e.getLastScan()));
        return v;
    }

    public static DcimDiscoveryDiffVO diff(DcimDiscoveryDiff e) {
        DcimDiscoveryDiffVO v = new DcimDiscoveryDiffVO();
        v.setId(str(e.getId()));
        v.setDelFlag(e.getDelFlag());
        v.setRevision(e.getRevision());
        v.setTaskId(str(e.getTaskId()));
        v.setDeviceId(str(e.getDeviceId()));
        v.setDiffType(e.getDiffType());
        v.setDetail(e.getDetail());
        v.setConfirmed(e.getConfirmed());
        return v;
    }

    public static DcimReportVO report(DcimReport e) {
        DcimReportVO v = new DcimReportVO();
        v.setId(str(e.getId()));
        v.setDelFlag(e.getDelFlag());
        v.setRevision(e.getRevision());
        v.setReportType(e.getReportType());
        v.setName(e.getName());
        v.setGeneratedAt(date(e.getGeneratedAt()));
        v.setSummary(e.getSummary());
        return v;
    }

    public static DcimFloorplanVO floorplan(DcimFloorplan e) {
        DcimFloorplanVO v = new DcimFloorplanVO();
        v.setId(str(e.getId()));
        v.setDelFlag(e.getDelFlag());
        v.setRevision(e.getRevision());
        v.setDrawingName(e.getDrawingName());
        v.setSiteName(e.getSiteName());
        v.setDocJson(e.getDocJson());
        return v;
    }
}
