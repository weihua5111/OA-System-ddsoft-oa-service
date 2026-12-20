package org.flowengine.asset.application.service;

import org.flowengine.asset.application.vo.BillItemVO;
import org.flowengine.asset.application.vo.BillVO;
import org.flowengine.asset.application.vo.BomItemVO;
import org.flowengine.asset.application.vo.BomVO;
import org.flowengine.asset.application.vo.MaintPlanVO;
import org.flowengine.asset.application.vo.SparePartVO;
import org.flowengine.asset.application.vo.SpareTxnVO;
import org.flowengine.asset.application.vo.StockInItemVO;
import org.flowengine.asset.application.vo.StockInVO;
import org.flowengine.asset.domain.model.entity.AssetBill;
import org.flowengine.asset.domain.model.entity.AssetBillItem;
import org.flowengine.asset.domain.model.entity.AssetBom;
import org.flowengine.asset.domain.model.entity.AssetBomItem;
import org.flowengine.asset.domain.model.entity.AssetMaintPlan;
import org.flowengine.asset.domain.model.entity.AssetSparePart;
import org.flowengine.asset.domain.model.entity.AssetSpareTxn;
import org.flowengine.asset.domain.model.entity.AssetStockIn;
import org.flowengine.asset.domain.model.entity.AssetStockInItem;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.beans.BeanUtils;

import java.time.LocalDate;
import java.util.List;

/**
 * M2 出参组装。为什么逐字段列忽略项：BeanUtils 对 Long→String 与日期类型不保证转换，
 * 显式赋值可避免雪花 ID 精度丢失和日期格式依赖容器默认时区。
 */
public final class M2Assembler {

    private M2Assembler() {
    }

    public static BillVO bill(AssetBill entity, List<BillItemVO> items) {
        BillVO vo = new BillVO();
        BeanUtils.copyProperties(entity, vo, "id", "applicantId", "deptId", "approverId", "expectedDate");
        vo.setId(str(entity.getId()));
        vo.setApplicantId(str(entity.getApplicantId()));
        vo.setDeptId(str(entity.getDeptId()));
        vo.setApproverId(str(entity.getApproverId()));
        vo.setExpectedDate(str(entity.getExpectedDate()));
        vo.setItems(items == null ? List.of() : items);
        return vo;
    }

    public static BillItemVO billItem(AssetBillItem entity) {
        BillItemVO vo = new BillItemVO();
        BeanUtils.copyProperties(entity, vo, "id", "billId", "assetId");
        vo.setId(str(entity.getId()));
        vo.setBillId(str(entity.getBillId()));
        vo.setAssetId(str(entity.getAssetId()));
        return vo;
    }

    public static MaintPlanVO maintPlan(AssetMaintPlan entity) {
        MaintPlanVO vo = new MaintPlanVO();
        BeanUtils.copyProperties(entity, vo, "id", "assigneeId", "nextDue", "lastDone");
        vo.setId(str(entity.getId()));
        vo.setAssigneeId(str(entity.getAssigneeId()));
        vo.setNextDue(str(entity.getNextDue()));
        vo.setLastDone(str(entity.getLastDone()));
        return vo;
    }

    public static StockInVO stockIn(AssetStockIn entity, List<StockInItemVO> items) {
        StockInVO vo = new StockInVO();
        BeanUtils.copyProperties(entity, vo, "id", "supplierId", "operatorId");
        vo.setId(str(entity.getId()));
        vo.setSupplierId(str(entity.getSupplierId()));
        vo.setOperatorId(str(entity.getOperatorId()));
        vo.setItems(items == null ? List.of() : items);
        return vo;
    }

    public static StockInItemVO stockInItem(AssetStockInItem entity) {
        StockInItemVO vo = new StockInItemVO();
        BeanUtils.copyProperties(entity, vo, "id", "stockInId");
        vo.setId(str(entity.getId()));
        vo.setStockInId(str(entity.getStockInId()));
        return vo;
    }

    public static SparePartVO sparePart(AssetSparePart entity) {
        SparePartVO vo = new SparePartVO();
        BeanUtils.copyProperties(entity, vo, "id", "lastTxnDate");
        vo.setId(str(entity.getId()));
        vo.setLastTxnDate(str(entity.getLastTxnDate()));
        return vo;
    }

    public static SpareTxnVO spareTxn(AssetSpareTxn entity) {
        SpareTxnVO vo = new SpareTxnVO();
        BeanUtils.copyProperties(entity, vo, "id", "operatorId", "txnTime");
        vo.setId(str(entity.getId()));
        vo.setOperatorId(str(entity.getOperatorId()));
        vo.setTxnTime(entity.getTxnTime() == null ? null : entity.getTxnTime().toString());
        return vo;
    }

    public static BomVO bom(AssetBom entity, List<BomItemVO> items) {
        BomVO vo = new BomVO();
        BeanUtils.copyProperties(entity, vo, "id", "assetId", "effectiveDate");
        vo.setId(str(entity.getId()));
        vo.setAssetId(str(entity.getAssetId()));
        vo.setEffectiveDate(str(entity.getEffectiveDate()));
        vo.setItems(items == null ? List.of() : items);
        return vo;
    }

    public static BomItemVO bomItem(AssetBomItem entity) {
        BomItemVO vo = new BomItemVO();
        BeanUtils.copyProperties(entity, vo, "id", "bomId", "assetId");
        vo.setId(str(entity.getId()));
        vo.setBomId(str(entity.getBomId()));
        vo.setAssetId(str(entity.getAssetId()));
        return vo;
    }

    public static String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    /** 日期入参统一 YYYY-MM-DD，解析失败走业务异常，避免 500 */
    public static LocalDate date(String value) {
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
