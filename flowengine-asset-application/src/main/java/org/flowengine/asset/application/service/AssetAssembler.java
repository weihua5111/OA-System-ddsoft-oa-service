package org.flowengine.asset.application.service;

import org.flowengine.asset.application.vo.AssetDetailVO;
import org.flowengine.asset.application.vo.AssetEventVO;
import org.flowengine.asset.application.vo.AssetInfoVO;
import org.flowengine.asset.application.vo.AttachmentVO;
import org.flowengine.asset.application.vo.AuditLogVO;
import org.flowengine.asset.application.vo.LabelVO;
import org.flowengine.asset.domain.model.entity.AssetCategory;
import org.flowengine.asset.domain.model.entity.AssetEvent;
import org.flowengine.asset.domain.model.entity.AssetInfo;
import org.flowengine.asset.domain.model.entity.AssetLocation;
import org.flowengine.asset.domain.model.entity.Attachment;
import org.flowengine.asset.domain.model.entity.AuditLog;
import org.flowengine.asset.domain.model.entity.Label;
import org.springframework.beans.BeanUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * 台账出参组装。20261219-chenweihua：分类名/位置路径在调用前一次性批量取回，
 * 这里只做内存查表；逐行查库会让台账分页变成 N+1。
 */
public final class AssetAssembler {

    private AssetAssembler() {
    }

    public static AssetInfoVO toInfo(AssetInfo info, Map<Long, AssetCategory> categories,
                                     Map<Long, AssetLocation> locations, boolean sensitive) {
        AssetInfoVO vo = new AssetInfoVO();
        fill(vo, info, categories, locations, sensitive);
        return vo;
    }

    public static AssetDetailVO toDetail(AssetInfo info, Map<Long, AssetCategory> categories,
                                         Map<Long, AssetLocation> locations, boolean sensitive,
                                         String supplierName) {
        AssetDetailVO vo = new AssetDetailVO();
        fill(vo, info, categories, locations, sensitive);
        vo.setSerialNo(info.getSerialNo());
        vo.setRfidNo(info.getRfidNo());
        vo.setBrandName(info.getBrandName());
        vo.setModel(info.getModel());
        vo.setUnit(info.getUnit());
        vo.setQuantity(str(info.getQuantity()));
        vo.setExtJson(info.getExtJson());
        vo.setDeptId(str(info.getDeptId()));
        vo.setOwnerUserId(str(info.getOwnerUserId()));
        vo.setUserId(str(info.getUserId()));
        vo.setKeeperUserId(str(info.getKeeperUserId()));
        vo.setAccumulatedDepreciation(sensitive ? money(info.getAccumulatedDepreciation()) : null);
        vo.setImpairment(sensitive ? money(info.getImpairment()) : null);
        vo.setRemark(info.getRemark());
        vo.setExternalSystem(info.getExternalSystem());
        vo.setExternalNo(info.getExternalNo());
        vo.setBarcode(info.getBarcode());
        vo.setCostCenter(info.getCostCenter());
        vo.setPurchaseDate(str(info.getPurchaseDate()));
        vo.setEnableDate(str(info.getEnableDate()));
        vo.setUsefulLife(info.getUsefulLife());
        vo.setSalvageRate(info.getSalvageRate());
        vo.setSalvageValue(sensitive ? money(info.getSalvageValue()) : null);
        vo.setDepreciationMethod(info.getDepreciationMethod());
        vo.setDepreciationStartPeriod(info.getDepreciationStartPeriod());
        vo.setSupplierId(str(info.getSupplierId()));
        vo.setSupplierName(supplierName);
        vo.setPurchaseContractNo(info.getPurchaseContractNo());
        vo.setPurchaseOrderNo(info.getPurchaseOrderNo());
        vo.setInvoiceNo(info.getInvoiceNo());
        vo.setAcceptBillNo(info.getAcceptBillNo());
        vo.setWarrantyStart(str(info.getWarrantyStart()));
        vo.setWarrantyTerms(info.getWarrantyTerms());
        vo.setMaintCycle(info.getMaintCycle());
        vo.setMaintContractId(str(info.getMaintContractId()));
        vo.setLastMaintDate(str(info.getLastMaintDate()));
        vo.setLastInspectDate(str(info.getLastInspectDate()));
        vo.setMeterValue(info.getMeterValue());
        vo.setMeterUnit(info.getMeterUnit());
        vo.setMainImageFileId(str(info.getMainImageFileId()));
        vo.setIdleDays(info.getIdleDays());
        vo.setRepairCount(info.getRepairCount());
        vo.setRepairCost(sensitive ? money(info.getRepairCost()) : null);
        vo.setDowntimeHours(info.getDowntimeHours());
        // 20261220-chenweihua：补实体已有字段，详情页不再把有值字段显示成「—」
        vo.setCategoryPath(info.getCategoryPath());
        vo.setBrandId(str(info.getBrandId()));
        vo.setIsFixedAsset(info.getIsFixedAsset());
        vo.setIsItAsset(info.getIsItAsset());
        vo.setIsIdle(info.getIsIdle());
        vo.setIsUnderWarranty(info.getIsUnderWarranty());
        vo.setCurrency(info.getCurrency());
        vo.setIsDepreciatedFull(info.getIsDepreciatedFull());
        vo.setValueConfirmed(info.getValueConfirmed());
        vo.setBookId(str(info.getBookId()));
        vo.setCreateBy(str(info.getCreateBy()));
        vo.setCreateTime(info.getCreateTime() == null ? null : info.getCreateTime().toString());
        vo.setUpdateBy(str(info.getUpdateBy()));
        vo.setUpdateTime(info.getUpdateTime() == null ? null : info.getUpdateTime().toString());
        return vo;
    }

    public static List<AssetInfoVO> toInfos(List<AssetInfo> infos, Map<Long, AssetCategory> categories,
                                            Map<Long, AssetLocation> locations, boolean sensitive) {
        return infos.stream().map(info -> toInfo(info, categories, locations, sensitive)).toList();
    }

    public static AssetEventVO event(AssetEvent event) {
        AssetEventVO vo = new AssetEventVO();
        BeanUtils.copyProperties(event, vo, "id", "assetId", "billId", "operator");
        vo.setId(str(event.getId()));
        vo.setAssetId(str(event.getAssetId()));
        vo.setBillId(str(event.getBillId()));
        vo.setOperator(str(event.getOperator()));
        return vo;
    }

    public static AttachmentVO attachment(Attachment attachment) {
        AttachmentVO vo = new AttachmentVO();
        BeanUtils.copyProperties(attachment, vo, "id", "assetId", "fileId", "createBy");
        vo.setId(str(attachment.getId()));
        vo.setAssetId(str(attachment.getAssetId()));
        vo.setFileId(str(attachment.getFileId()));
        vo.setCreateBy(str(attachment.getCreateBy()));
        return vo;
    }

    public static LabelVO label(Label label) {
        LabelVO vo = new LabelVO();
        BeanUtils.copyProperties(label, vo, "id", "assetId");
        vo.setId(str(label.getId()));
        vo.setAssetId(str(label.getAssetId()));
        return vo;
    }

    public static AuditLogVO auditLog(AuditLog log) {
        AuditLogVO vo = new AuditLogVO();
        BeanUtils.copyProperties(log, vo, "id", "recordId");
        vo.setId(str(log.getId()));
        vo.setRecordId(str(log.getRecordId()));
        return vo;
    }

    private static void fill(AssetInfoVO vo, AssetInfo info, Map<Long, AssetCategory> categories,
                             Map<Long, AssetLocation> locations, boolean sensitive) {
        BeanUtils.copyProperties(info, vo, "id", "categoryId", "deptId", "locationId", "ownerUserId",
                "originalValue", "netValue", "warrantyEnd", "nextMaintDate", "quantity");
        vo.setId(str(info.getId()));
        vo.setCategoryId(str(info.getCategoryId()));
        vo.setLocationId(str(info.getLocationId()));
        AssetCategory category = categories == null ? null : categories.get(info.getCategoryId());
        vo.setCategoryName(category == null ? null : category.getCategoryName());
        AssetLocation location = locations == null ? null : locations.get(info.getLocationId());
        vo.setLocationPath(location == null ? null : location.getLocationPath());
        vo.setOriginalValue(sensitive ? money(info.getOriginalValue()) : null);
        vo.setNetValue(sensitive ? money(info.getNetValue()) : null);
        vo.setWarrantyEnd(str(info.getWarrantyEnd()));
        vo.setNextMaintDate(str(info.getNextMaintDate()));
    }

    private static String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static String money(BigDecimal value) {
        return value == null ? null : value.toPlainString();
    }

    private static String str(LocalDate value) {
        return value == null ? null : value.toString();
    }
}
