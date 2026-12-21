package org.flowengine.asset.application.service;

import org.flowengine.asset.application.vo.*;
import org.flowengine.asset.domain.model.entity.*;

/**
 * F1 三赛道出参组装。为什么集中：ID 与日期统一转字符串，避免雪花 ID 在浏览器丢精度；
 * 复用 F0Assembler.str 的口径，三赛道与 M1/M2/F0 出参保持一致。
 */
public final class F1Assembler {

    private F1Assembler() {
    }

    private static String str(Object value) {
        return F0Assembler.str(value);
    }

    private static String date(Object value) {
        return value == null ? null : value.toString();
    }

    public static IdcRackVO idcRack(AssetIdcRack e) {
        IdcRackVO v = new IdcRackVO();
        v.setId(str(e.getId()));
        v.setRackCode(e.getRackCode());
        v.setRackName(e.getRackName());
        v.setLocationId(str(e.getLocationId()));
        v.setUTotal(e.getUTotal());
        v.setPowerLimitKw(e.getPowerLimitKw());
        v.setUsedU(e.getUsedU());
        v.setWeightLimitKg(e.getWeightLimitKg());
        v.setRowNo(e.getRowNo());
        v.setColNo(e.getColNo());
        v.setOrientation(e.getOrientation());
        v.setStatus(e.getStatus());
        v.setRemark(e.getRemark());
        v.setDelFlag(e.getDelFlag());
        v.setRevision(e.getRevision());
        return v;
    }

    public static IdcRackUnitVO idcRackUnit(AssetIdcRackUnit e) {
        IdcRackUnitVO v = new IdcRackUnitVO();
        v.setId(str(e.getId()));
        v.setRackId(str(e.getRackId()));
        v.setUStart(e.getUStart());
        v.setUCount(e.getUCount());
        v.setAssetId(str(e.getAssetId()));
        v.setDeviceName(e.getDeviceName());
        v.setStatus(e.getStatus());
        v.setDelFlag(e.getDelFlag());
        v.setRevision(e.getRevision());
        return v;
    }

    public static IdcIpSubnetVO idcIpSubnet(AssetIdcIpSubnet e) {
        IdcIpSubnetVO v = new IdcIpSubnetVO();
        v.setId(str(e.getId()));
        v.setSubnetCidr(e.getSubnetCidr());
        v.setSubnetName(e.getSubnetName());
        v.setGateway(e.getGateway());
        v.setVlanId(e.getVlanId());
        v.setIpVersion(e.getIpVersion());
        v.setStatus(e.getStatus());
        v.setDelFlag(e.getDelFlag());
        v.setRevision(e.getRevision());
        return v;
    }

    public static IdcIpAddrVO idcIpAddr(AssetIdcIpAddr e) {
        IdcIpAddrVO v = new IdcIpAddrVO();
        v.setId(str(e.getId()));
        v.setSubnetId(str(e.getSubnetId()));
        v.setIp(e.getIp());
        v.setMac(e.getMac());
        v.setBindAssetId(str(e.getBindAssetId()));
        v.setBindPort(e.getBindPort());
        v.setIsPrimary(e.getIsPrimary());
        v.setStatus(e.getStatus());
        v.setDelFlag(e.getDelFlag());
        v.setRevision(e.getRevision());
        return v;
    }

    public static IdcPortVO idcPort(AssetIdcPort e) {
        IdcPortVO v = new IdcPortVO();
        v.setId(str(e.getId()));
        v.setAssetId(str(e.getAssetId()));
        v.setPortName(e.getPortName());
        v.setPortType(e.getPortType());
        v.setSpeed(e.getSpeed());
        v.setMac(e.getMac());
        v.setStatus(e.getStatus());
        v.setDelFlag(e.getDelFlag());
        v.setRevision(e.getRevision());
        return v;
    }

    public static IdcCableVO idcCable(AssetIdcCable e) {
        IdcCableVO v = new IdcCableVO();
        v.setId(str(e.getId()));
        v.setFromPortId(str(e.getFromPortId()));
        v.setToPortId(str(e.getToPortId()));
        v.setCableType(e.getCableType());
        v.setLengthM(e.getLengthM());
        v.setStatus(e.getStatus());
        v.setDelFlag(e.getDelFlag());
        v.setRevision(e.getRevision());
        return v;
    }

    public static IdcTopoNodeVO idcTopoNode(AssetIdcTopoNode e) {
        IdcTopoNodeVO v = new IdcTopoNodeVO();
        v.setId(str(e.getId()));
        v.setAssetId(str(e.getAssetId()));
        v.setPosX(e.getPosX());
        v.setPosY(e.getPosY());
        v.setStatus(e.getStatus());
        v.setDelFlag(e.getDelFlag());
        v.setRevision(e.getRevision());
        return v;
    }

    public static IdcTopoEdgeVO idcTopoEdge(AssetIdcTopoEdge e) {
        IdcTopoEdgeVO v = new IdcTopoEdgeVO();
        v.setId(str(e.getId()));
        v.setFromAssetId(str(e.getFromAssetId()));
        v.setToAssetId(str(e.getToAssetId()));
        v.setEdgeType(e.getEdgeType());
        v.setLabel(e.getLabel());
        v.setDelFlag(e.getDelFlag());
        v.setRevision(e.getRevision());
        return v;
    }

    public static MfgOeeRecordVO mfgOeeRecord(AssetMfgOeeRecord e) {
        MfgOeeRecordVO v = new MfgOeeRecordVO();
        v.setId(str(e.getId()));
        v.setAssetId(str(e.getAssetId()));
        v.setStatDate(date(e.getStatDate()));
        v.setPlanMinutes(e.getPlanMinutes());
        v.setRunMinutes(e.getRunMinutes());
        v.setIdealCycleSec(e.getIdealCycleSec());
        v.setOutputQty(e.getOutputQty());
        v.setDefectQty(e.getDefectQty());
        v.setAvailability(e.getAvailability());
        v.setPerformance(e.getPerformance());
        v.setQuality(e.getQuality());
        v.setOee(e.getOee());
        v.setDelFlag(e.getDelFlag());
        v.setRevision(e.getRevision());
        return v;
    }

    public static MfgWoMetricVO mfgWoMetric(AssetMfgWoMetric e) {
        MfgWoMetricVO v = new MfgWoMetricVO();
        v.setId(str(e.getId()));
        v.setWoId(e.getWoId());
        v.setAssetId(str(e.getAssetId()));
        v.setResponseMin(e.getResponseMin());
        v.setRepairMin(e.getRepairMin());
        v.setDowntimeMin(e.getDowntimeMin());
        v.setHangMin(e.getHangMin());
        v.setPartsChanged(e.getPartsChanged());
        v.setStartTime(date(e.getStartTime()));
        v.setFinishTime(date(e.getFinishTime()));
        v.setDelFlag(e.getDelFlag());
        v.setRevision(e.getRevision());
        return v;
    }

    public static MfgPmPlanVO mfgPmPlan(AssetMfgPmPlan e) {
        MfgPmPlanVO v = new MfgPmPlanVO();
        v.setId(str(e.getId()));
        v.setPlanNo(e.getPlanNo());
        v.setAssetId(str(e.getAssetId()));
        v.setPlanName(e.getPlanName());
        v.setCycleDays(e.getCycleDays());
        v.setNextDueDate(date(e.getNextDueDate()));
        v.setInspectItemIds(e.getInspectItemIds());
        v.setStatus(e.getStatus());
        v.setDelFlag(e.getDelFlag());
        v.setRevision(e.getRevision());
        return v;
    }

    public static MfgBudgetVO mfgBudget(AssetMfgBudget e) {
        MfgBudgetVO v = new MfgBudgetVO();
        v.setId(str(e.getId()));
        v.setBudgetCode(e.getBudgetCode());
        v.setBudgetName(e.getBudgetName());
        v.setFiscalYear(e.getFiscalYear());
        v.setTotalAmount(e.getTotalAmount());
        v.setUsedAmount(e.getUsedAmount());
        v.setStatus(e.getStatus());
        v.setDelFlag(e.getDelFlag());
        v.setRevision(e.getRevision());
        return v;
    }

    public static MfgBudgetItemVO mfgBudgetItem(AssetMfgBudgetItem e) {
        MfgBudgetItemVO v = new MfgBudgetItemVO();
        v.setId(str(e.getId()));
        v.setBudgetId(str(e.getBudgetId()));
        v.setBizType(e.getBizType());
        v.setBizId(e.getBizId());
        v.setBizName(e.getBizName());
        v.setAmount(e.getAmount());
        v.setRemark(e.getRemark());
        v.setDelFlag(e.getDelFlag());
        v.setRevision(e.getRevision());
        return v;
    }

    public static ItsSlaPolicyVO itsSlaPolicy(AssetItsSlaPolicy e) {
        ItsSlaPolicyVO v = new ItsSlaPolicyVO();
        v.setId(str(e.getId()));
        v.setPolicyName(e.getPolicyName());
        v.setPriority(e.getPriority());
        v.setSite(e.getSite());
        v.setBizLine(e.getBizLine());
        v.setResponseMin(e.getResponseMin());
        v.setResolveMin(e.getResolveMin());
        v.setEscalateMin(e.getEscalateMin());
        v.setEscalateTo(e.getEscalateTo());
        v.setStatus(e.getStatus());
        v.setDelFlag(e.getDelFlag());
        v.setRevision(e.getRevision());
        return v;
    }

    public static ItsSlaRecordVO itsSlaRecord(AssetItsSlaRecord e) {
        ItsSlaRecordVO v = new ItsSlaRecordVO();
        v.setId(str(e.getId()));
        v.setBizType(e.getBizType());
        v.setBizId(e.getBizId());
        v.setPolicyId(str(e.getPolicyId()));
        v.setStartTime(date(e.getStartTime()));
        v.setResponseDue(date(e.getResponseDue()));
        v.setResolveDue(date(e.getResolveDue()));
        v.setRespondedAt(date(e.getRespondedAt()));
        v.setResolvedAt(date(e.getResolvedAt()));
        v.setBreachFlag(e.getBreachFlag());
        v.setEscalateLevel(e.getEscalateLevel());
        v.setStatus(e.getStatus());
        v.setDelFlag(e.getDelFlag());
        v.setRevision(e.getRevision());
        return v;
    }

    public static ItsCiRelationVO itsCiRelation(AssetItsCiRelation e) {
        ItsCiRelationVO v = new ItsCiRelationVO();
        v.setId(str(e.getId()));
        v.setFromAssetId(str(e.getFromAssetId()));
        v.setToAssetId(str(e.getToAssetId()));
        v.setRelationType(e.getRelationType());
        v.setStatus(e.getStatus());
        v.setDelFlag(e.getDelFlag());
        v.setRevision(e.getRevision());
        return v;
    }

    public static ItsChangeImpactVO itsChangeImpact(AssetItsChangeImpact e) {
        ItsChangeImpactVO v = new ItsChangeImpactVO();
        v.setId(str(e.getId()));
        v.setAssetId(str(e.getAssetId()));
        v.setChangeDesc(e.getChangeDesc());
        v.setImpactLevel(e.getImpactLevel());
        v.setAffectedAssetIds(e.getAffectedAssetIds());
        v.setStatus(e.getStatus());
        v.setDelFlag(e.getDelFlag());
        v.setRevision(e.getRevision());
        return v;
    }
}
