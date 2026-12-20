package org.flowengine.asset.application.service;

import org.flowengine.asset.application.vo.ApiKeyVO;
import org.flowengine.asset.application.vo.WebhookSubVO;
import org.flowengine.asset.application.vo.ApiCallLogVO;
import org.flowengine.asset.application.vo.IntegrationConfigVO;
import org.flowengine.asset.application.vo.DepreciationPeriodVO;
import org.flowengine.asset.application.vo.DepreciationVO;
import org.flowengine.asset.application.vo.SelfServiceTaskVO;
import org.flowengine.asset.application.vo.InspectionPlanVO;
import org.flowengine.asset.application.vo.InspectionItemVO;
import org.flowengine.asset.application.vo.InspectionTaskVO;
import org.flowengine.asset.application.vo.InspectionRecordVO;
import org.flowengine.asset.application.vo.ComplianceDeviceVO;
import org.flowengine.asset.application.vo.InspectCertVO;
import org.flowengine.asset.application.vo.PurchaseOrderVO;
import org.flowengine.asset.application.vo.PurchaseOrderItemVO;
import org.flowengine.asset.application.vo.AcceptanceVO;
import org.flowengine.asset.application.vo.KnowledgeVO;
import org.flowengine.asset.application.vo.KnowledgeUsageVO;
import org.flowengine.asset.application.vo.InventoryTaskVO;
import org.flowengine.asset.domain.model.entity.AssetApiKey;
import org.flowengine.asset.domain.model.entity.AssetWebhookSub;
import org.flowengine.asset.domain.model.entity.AssetApiCallLog;
import org.flowengine.asset.domain.model.entity.AssetIntegrationConfig;
import org.flowengine.asset.domain.model.entity.AssetDepreciationPeriod;
import org.flowengine.asset.domain.model.entity.AssetDepreciation;
import org.flowengine.asset.domain.model.entity.AssetSelfServiceTask;
import org.flowengine.asset.domain.model.entity.AssetInspectionPlan;
import org.flowengine.asset.domain.model.entity.AssetInspectionItem;
import org.flowengine.asset.domain.model.entity.AssetInspectionTask;
import org.flowengine.asset.domain.model.entity.AssetInspectionRecord;
import org.flowengine.asset.domain.model.entity.AssetComplianceDevice;
import org.flowengine.asset.domain.model.entity.AssetInspectCert;
import org.flowengine.asset.domain.model.entity.AssetPurchaseOrder;
import org.flowengine.asset.domain.model.entity.AssetPurchaseOrderItem;
import org.flowengine.asset.domain.model.entity.AssetAcceptance;
import org.flowengine.asset.domain.model.entity.AssetKnowledge;
import org.flowengine.asset.domain.model.entity.AssetKnowledgeUsage;
import org.flowengine.asset.domain.model.entity.AssetInventoryTask;

/** F0 出参组装；Long/日期转字符串，避免雪花 ID 精度丢失与日期格式依赖。 */
public final class F0Assembler {

    private F0Assembler() {}

    public static ApiKeyVO apiKey(AssetApiKey entity) {
        ApiKeyVO vo = new ApiKeyVO();
        vo.setId(str(entity.getId()));
        vo.setAccessKey(entity.getAccessKey());
        vo.setSecretHash(entity.getSecretHash());
        vo.setKeyName(entity.getKeyName());
        vo.setStatus(entity.getStatus());
        vo.setScopes(entity.getScopes());
        vo.setLastUsedAt(entity.getLastUsedAt() == null ? null : entity.getLastUsedAt().toString());
        vo.setExpireAt(entity.getExpireAt() == null ? null : entity.getExpireAt().toString());
        vo.setRemark(entity.getRemark());
        vo.setRevision(entity.getRevision());
        return vo;
    }

    public static WebhookSubVO webhookSub(AssetWebhookSub entity) {
        WebhookSubVO vo = new WebhookSubVO();
        vo.setId(str(entity.getId()));
        vo.setSubName(entity.getSubName());
        vo.setEventTypes(entity.getEventTypes());
        vo.setEndpointUrl(entity.getEndpointUrl());
        vo.setSecret(entity.getSecret());
        vo.setStatus(entity.getStatus());
        vo.setLastPushAt(entity.getLastPushAt() == null ? null : entity.getLastPushAt().toString());
        vo.setFailCount(entity.getFailCount());
        vo.setRemark(entity.getRemark());
        vo.setRevision(entity.getRevision());
        return vo;
    }

    public static ApiCallLogVO apiCallLog(AssetApiCallLog entity) {
        ApiCallLogVO vo = new ApiCallLogVO();
        vo.setId(str(entity.getId()));
        vo.setAccessKey(entity.getAccessKey());
        vo.setApiPath(entity.getApiPath());
        vo.setHttpMethod(entity.getHttpMethod());
        vo.setRequestIp(entity.getRequestIp());
        vo.setRequestParams(entity.getRequestParams());
        vo.setResponseCode(entity.getResponseCode());
        vo.setCostMs(str(entity.getCostMs()));
        vo.setSuccessFlag(entity.getSuccessFlag());
        vo.setErrorMsg(entity.getErrorMsg());
        vo.setCallTime(entity.getCallTime() == null ? null : entity.getCallTime().toString());
        return vo;
    }

    public static IntegrationConfigVO integrationConfig(AssetIntegrationConfig entity) {
        IntegrationConfigVO vo = new IntegrationConfigVO();
        vo.setId(str(entity.getId()));
        vo.setConfigCode(entity.getConfigCode());
        vo.setConfigName(entity.getConfigName());
        vo.setIntegrationType(entity.getIntegrationType());
        vo.setEndpointUrl(entity.getEndpointUrl());
        vo.setAuthConfig(entity.getAuthConfig());
        vo.setStatus(entity.getStatus());
        vo.setRemark(entity.getRemark());
        vo.setRevision(entity.getRevision());
        return vo;
    }

    public static DepreciationPeriodVO depreciationPeriod(AssetDepreciationPeriod entity) {
        DepreciationPeriodVO vo = new DepreciationPeriodVO();
        vo.setId(str(entity.getId()));
        vo.setPeriod(entity.getPeriod());
        vo.setPeriodStart(entity.getPeriodStart() == null ? null : entity.getPeriodStart().toString());
        vo.setPeriodEnd(entity.getPeriodEnd() == null ? null : entity.getPeriodEnd().toString());
        vo.setStatus(entity.getStatus());
        vo.setAssetCount(entity.getAssetCount());
        vo.setTotalAmount(entity.getTotalAmount());
        vo.setVoucherNo(entity.getVoucherNo());
        vo.setCloseTime(entity.getCloseTime() == null ? null : entity.getCloseTime().toString());
        vo.setRemark(entity.getRemark());
        vo.setRevision(entity.getRevision());
        return vo;
    }

    public static DepreciationVO depreciation(AssetDepreciation entity) {
        DepreciationVO vo = new DepreciationVO();
        vo.setId(str(entity.getId()));
        vo.setPeriod(entity.getPeriod());
        vo.setAssetId(str(entity.getAssetId()));
        vo.setAssetNo(entity.getAssetNo());
        vo.setAssetName(entity.getAssetName());
        vo.setMethod(entity.getMethod());
        vo.setOriginalValue(entity.getOriginalValue());
        vo.setUsefulLife(entity.getUsefulLife());
        vo.setUsedMonths(entity.getUsedMonths());
        vo.setPeriodAmount(entity.getPeriodAmount());
        vo.setAccumulatedBefore(entity.getAccumulatedBefore());
        vo.setAccumulatedAfter(entity.getAccumulatedAfter());
        vo.setNetValue(entity.getNetValue());
        vo.setTailAdjust(entity.getTailAdjust());
        vo.setVoucherNo(entity.getVoucherNo());
        vo.setPostStatus(entity.getPostStatus());
        vo.setCalcNote(entity.getCalcNote());
        vo.setRevision(entity.getRevision());
        return vo;
    }

    public static SelfServiceTaskVO selfServiceTask(AssetSelfServiceTask entity) {
        SelfServiceTaskVO vo = new SelfServiceTaskVO();
        vo.setId(str(entity.getId()));
        vo.setTaskNo(entity.getTaskNo());
        vo.setTaskType(entity.getTaskType());
        vo.setTitle(entity.getTitle());
        vo.setAssetIds(entity.getAssetIds());
        vo.setAssigneeId(str(entity.getAssigneeId()));
        vo.setAssigneeName(entity.getAssigneeName());
        vo.setStatus(entity.getStatus());
        vo.setDueDate(entity.getDueDate() == null ? null : entity.getDueDate().toString());
        vo.setConfirmTime(entity.getConfirmTime() == null ? null : entity.getConfirmTime().toString());
        vo.setSourceBillNo(entity.getSourceBillNo());
        vo.setRemark(entity.getRemark());
        vo.setRevision(entity.getRevision());
        return vo;
    }

    public static InspectionPlanVO inspectionPlan(AssetInspectionPlan entity) {
        InspectionPlanVO vo = new InspectionPlanVO();
        vo.setId(str(entity.getId()));
        vo.setPlanNo(entity.getPlanNo());
        vo.setName(entity.getName());
        vo.setAssetIds(entity.getAssetIds());
        vo.setCycleValue(entity.getCycleValue());
        vo.setCycleUnit(entity.getCycleUnit());
        vo.setAssigneeId(str(entity.getAssigneeId()));
        vo.setAssigneeName(entity.getAssigneeName());
        vo.setSopCode(entity.getSopCode());
        vo.setSopVersion(entity.getSopVersion());
        vo.setNextDue(entity.getNextDue() == null ? null : entity.getNextDue().toString());
        vo.setLastDone(entity.getLastDone() == null ? null : entity.getLastDone().toString());
        vo.setStatus(entity.getStatus());
        vo.setRemark(entity.getRemark());
        vo.setRevision(entity.getRevision());
        return vo;
    }

    public static InspectionItemVO inspectionItem(AssetInspectionItem entity) {
        InspectionItemVO vo = new InspectionItemVO();
        vo.setId(str(entity.getId()));
        vo.setPlanId(str(entity.getPlanId()));
        vo.setItemName(entity.getItemName());
        vo.setStandardValue(entity.getStandardValue());
        vo.setLowerLimit(entity.getLowerLimit());
        vo.setUpperLimit(entity.getUpperLimit());
        vo.setUnit(entity.getUnit());
        vo.setSortOrder(entity.getSortOrder());
        vo.setRevision(entity.getRevision());
        return vo;
    }

    public static InspectionTaskVO inspectionTask(AssetInspectionTask entity) {
        InspectionTaskVO vo = new InspectionTaskVO();
        vo.setId(str(entity.getId()));
        vo.setTaskNo(entity.getTaskNo());
        vo.setPlanId(str(entity.getPlanId()));
        vo.setPlanName(entity.getPlanName());
        vo.setAssetId(str(entity.getAssetId()));
        vo.setAssetNo(entity.getAssetNo());
        vo.setAssetName(entity.getAssetName());
        vo.setAssigneeId(str(entity.getAssigneeId()));
        vo.setAssigneeName(entity.getAssigneeName());
        vo.setDueDate(entity.getDueDate() == null ? null : entity.getDueDate().toString());
        vo.setStatus(entity.getStatus());
        vo.setLocation(entity.getLocation());
        vo.setWorkOrderNo(entity.getWorkOrderNo());
        vo.setRemark(entity.getRemark());
        vo.setRevision(entity.getRevision());
        return vo;
    }

    public static InspectionRecordVO inspectionRecord(AssetInspectionRecord entity) {
        InspectionRecordVO vo = new InspectionRecordVO();
        vo.setId(str(entity.getId()));
        vo.setTaskId(str(entity.getTaskId()));
        vo.setTaskNo(entity.getTaskNo());
        vo.setAssetId(str(entity.getAssetId()));
        vo.setOperatorId(str(entity.getOperatorId()));
        vo.setOperatorName(entity.getOperatorName());
        vo.setRecordTime(entity.getRecordTime() == null ? null : entity.getRecordTime().toString());
        vo.setLatitude(entity.getLatitude());
        vo.setLongitude(entity.getLongitude());
        vo.setPhotoFileIds(entity.getPhotoFileIds());
        vo.setReadings(entity.getReadings());
        vo.setResult(entity.getResult());
        vo.setAbnormalDesc(entity.getAbnormalDesc());
        vo.setWorkOrderNo(entity.getWorkOrderNo());
        vo.setRemark(entity.getRemark());
        vo.setRevision(entity.getRevision());
        return vo;
    }

    public static ComplianceDeviceVO complianceDevice(AssetComplianceDevice entity) {
        ComplianceDeviceVO vo = new ComplianceDeviceVO();
        vo.setId(str(entity.getId()));
        vo.setDeviceNo(entity.getDeviceNo());
        vo.setAssetId(str(entity.getAssetId()));
        vo.setAssetNo(entity.getAssetNo());
        vo.setDeviceName(entity.getDeviceName());
        vo.setDeviceType(entity.getDeviceType());
        vo.setSpec(entity.getSpec());
        vo.setCycleMonth(entity.getCycleMonth());
        vo.setLastVerifyDate(entity.getLastVerifyDate() == null ? null : entity.getLastVerifyDate().toString());
        vo.setNextVerifyDate(entity.getNextVerifyDate() == null ? null : entity.getNextVerifyDate().toString());
        vo.setCertNo(entity.getCertNo());
        vo.setVerifyOrg(entity.getVerifyOrg());
        vo.setCustodianId(str(entity.getCustodianId()));
        vo.setStatus(entity.getStatus());
        vo.setRemark(entity.getRemark());
        vo.setRevision(entity.getRevision());
        return vo;
    }

    public static InspectCertVO inspectCert(AssetInspectCert entity) {
        InspectCertVO vo = new InspectCertVO();
        vo.setId(str(entity.getId()));
        vo.setDeviceId(str(entity.getDeviceId()));
        vo.setDeviceNo(entity.getDeviceNo());
        vo.setCertNo(entity.getCertNo());
        vo.setCertType(entity.getCertType());
        vo.setCertFileId(str(entity.getCertFileId()));
        vo.setIssueDate(entity.getIssueDate() == null ? null : entity.getIssueDate().toString());
        vo.setExpireDate(entity.getExpireDate() == null ? null : entity.getExpireDate().toString());
        vo.setVerifyOrg(entity.getVerifyOrg());
        vo.setVerifyResult(entity.getVerifyResult());
        vo.setOperatorId(str(entity.getOperatorId()));
        vo.setRemark(entity.getRemark());
        vo.setRevision(entity.getRevision());
        return vo;
    }

    public static PurchaseOrderVO purchaseOrder(AssetPurchaseOrder entity) {
        PurchaseOrderVO vo = new PurchaseOrderVO();
        vo.setId(str(entity.getId()));
        vo.setOrderNo(entity.getOrderNo());
        vo.setSupplierId(str(entity.getSupplierId()));
        vo.setSupplierName(entity.getSupplierName());
        vo.setContractNo(entity.getContractNo());
        vo.setTotalAmount(entity.getTotalAmount());
        vo.setOrderDate(entity.getOrderDate() == null ? null : entity.getOrderDate().toString());
        vo.setExpectedDate(entity.getExpectedDate() == null ? null : entity.getExpectedDate().toString());
        vo.setStatus(entity.getStatus());
        vo.setRemark(entity.getRemark());
        vo.setRevision(entity.getRevision());
        return vo;
    }

    public static PurchaseOrderItemVO purchaseOrderItem(AssetPurchaseOrderItem entity) {
        PurchaseOrderItemVO vo = new PurchaseOrderItemVO();
        vo.setId(str(entity.getId()));
        vo.setOrderId(str(entity.getOrderId()));
        vo.setOrderNo(entity.getOrderNo());
        vo.setAssetName(entity.getAssetName());
        vo.setCategoryId(str(entity.getCategoryId()));
        vo.setSpec(entity.getSpec());
        vo.setModel(entity.getModel());
        vo.setQuantity(entity.getQuantity());
        vo.setReceivedQty(entity.getReceivedQty());
        vo.setUnit(entity.getUnit());
        vo.setUnitPrice(entity.getUnitPrice());
        vo.setAmount(entity.getAmount());
        vo.setRemark(entity.getRemark());
        vo.setRevision(entity.getRevision());
        return vo;
    }

    public static AcceptanceVO acceptance(AssetAcceptance entity) {
        AcceptanceVO vo = new AcceptanceVO();
        vo.setId(str(entity.getId()));
        vo.setAcceptanceNo(entity.getAcceptanceNo());
        vo.setOrderId(str(entity.getOrderId()));
        vo.setOrderNo(entity.getOrderNo());
        vo.setAcceptDate(entity.getAcceptDate() == null ? null : entity.getAcceptDate().toString());
        vo.setAcceptorId(str(entity.getAcceptorId()));
        vo.setAcceptorName(entity.getAcceptorName());
        vo.setItemCount(entity.getItemCount());
        vo.setCreatedAssetIds(entity.getCreatedAssetIds());
        vo.setStatus(entity.getStatus());
        vo.setRemark(entity.getRemark());
        vo.setRevision(entity.getRevision());
        return vo;
    }

    public static KnowledgeVO knowledge(AssetKnowledge entity) {
        KnowledgeVO vo = new KnowledgeVO();
        vo.setId(str(entity.getId()));
        vo.setCode(entity.getCode());
        vo.setTitle(entity.getTitle());
        vo.setFaultCode(entity.getFaultCode());
        vo.setFaultDesc(entity.getFaultDesc());
        vo.setCategory(entity.getCategory());
        vo.setCause(entity.getCause());
        vo.setSolution(entity.getSolution());
        vo.setSpareParts(entity.getSpareParts());
        vo.setLaborMinutes(entity.getLaborMinutes());
        vo.setScore(entity.getScore());
        vo.setRefCount(entity.getRefCount());
        vo.setStatus(entity.getStatus());
        vo.setSourceWoNo(entity.getSourceWoNo());
        vo.setRemark(entity.getRemark());
        vo.setRevision(entity.getRevision());
        return vo;
    }

    public static KnowledgeUsageVO knowledgeUsage(AssetKnowledgeUsage entity) {
        KnowledgeUsageVO vo = new KnowledgeUsageVO();
        vo.setId(str(entity.getId()));
        vo.setKnowledgeId(str(entity.getKnowledgeId()));
        vo.setKnowledgeCode(entity.getKnowledgeCode());
        vo.setWoNo(entity.getWoNo());
        vo.setFaultCode(entity.getFaultCode());
        vo.setUsedBy(str(entity.getUsedBy()));
        vo.setHelpfulFlag(entity.getHelpfulFlag());
        vo.setRemark(entity.getRemark());
        return vo;
    }

    public static InventoryTaskVO inventoryTask(AssetInventoryTask entity) {
        InventoryTaskVO vo = new InventoryTaskVO();
        vo.setId(str(entity.getId()));
        vo.setTaskNo(entity.getTaskNo());
        vo.setPlanNo(entity.getPlanNo());
        vo.setPlanName(entity.getPlanName());
        vo.setOwnerId(str(entity.getOwnerId()));
        vo.setOwnerName(entity.getOwnerName());
        vo.setScopeText(entity.getScopeText());
        vo.setAssetIds(entity.getAssetIds());
        vo.setMethod(entity.getMethod());
        vo.setStatus(entity.getStatus());
        vo.setDueDate(entity.getDueDate() == null ? null : entity.getDueDate().toString());
        vo.setCheckCount(entity.getCheckCount());
        vo.setDiffCount(entity.getDiffCount());
        vo.setLocationAbnormalCount(entity.getLocationAbnormalCount());
        vo.setRemark(entity.getRemark());
        vo.setDiffDetail(entity.getDiffDetail());
        vo.setRevision(entity.getRevision());
        return vo;
    }

    public static String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }
}
