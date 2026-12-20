package org.flowengine.asset.application.vo;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** F0 八项的复合出参。为什么集中：这些不是单表映射，单独成类比塞进实体 VO 更清晰。 */
public final class F0OperationVOs {

    private F0OperationVOs() {
    }

    /** F0-2 单条计提预览。 */
    public static class DepPreviewVO {
        private String assetId;
        private String assetNo;
        private String assetName;
        private String method;
        private BigDecimal originalValue;
        private BigDecimal periodAmount;
        private BigDecimal accumulatedBefore;
        private BigDecimal accumulatedAfter;
        private BigDecimal netValue;
        private BigDecimal tailAdjust;
        private String note;

        public String getAssetId() { return assetId; }
        public void setAssetId(String assetId) { this.assetId = assetId; }
        public String getAssetNo() { return assetNo; }
        public void setAssetNo(String assetNo) { this.assetNo = assetNo; }
        public String getAssetName() { return assetName; }
        public void setAssetName(String assetName) { this.assetName = assetName; }
        public String getMethod() { return method; }
        public void setMethod(String method) { this.method = method; }
        public BigDecimal getOriginalValue() { return originalValue; }
        public void setOriginalValue(BigDecimal originalValue) { this.originalValue = originalValue; }
        public BigDecimal getPeriodAmount() { return periodAmount; }
        public void setPeriodAmount(BigDecimal periodAmount) { this.periodAmount = periodAmount; }
        public BigDecimal getAccumulatedBefore() { return accumulatedBefore; }
        public void setAccumulatedBefore(BigDecimal accumulatedBefore) { this.accumulatedBefore = accumulatedBefore; }
        public BigDecimal getAccumulatedAfter() { return accumulatedAfter; }
        public void setAccumulatedAfter(BigDecimal accumulatedAfter) { this.accumulatedAfter = accumulatedAfter; }
        public BigDecimal getNetValue() { return netValue; }
        public void setNetValue(BigDecimal netValue) { this.netValue = netValue; }
        public BigDecimal getTailAdjust() { return tailAdjust; }
        public void setTailAdjust(BigDecimal tailAdjust) { this.tailAdjust = tailAdjust; }
        public String getNote() { return note; }
        public void setNote(String note) { this.note = note; }
    }

    /** F0-2 过账结果。 */
    public static class DepPostVO {
        private String period;
        private int count;
        private BigDecimal totalAmount;
        private List<String> voucherNos;

        public String getPeriod() { return period; }
        public void setPeriod(String period) { this.period = period; }
        public int getCount() { return count; }
        public void setCount(int count) { this.count = count; }
        public BigDecimal getTotalAmount() { return totalAmount; }
        public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }
        public List<String> getVoucherNos() { return voucherNos; }
        public void setVoucherNos(List<String> voucherNos) { this.voucherNos = voucherNos; }
    }

    /** F0-8 盘点三类清单。 */
    public static class InventoryListsVO {
        private Completion completion;
        private List<DiffRow> differences;
        private List<LocationRow> locationAbnormal;

        public Completion getCompletion() { return completion; }
        public void setCompletion(Completion completion) { this.completion = completion; }
        public List<DiffRow> getDifferences() { return differences; }
        public void setDifferences(List<DiffRow> differences) { this.differences = differences; }
        public List<LocationRow> getLocationAbnormal() { return locationAbnormal; }
        public void setLocationAbnormal(List<LocationRow> locationAbnormal) { this.locationAbnormal = locationAbnormal; }
    }

    public static class Completion {
        private int total;
        private int checked;
        private BigDecimal ratio;

        public int getTotal() { return total; }
        public void setTotal(int total) { this.total = total; }
        public int getChecked() { return checked; }
        public void setChecked(int checked) { this.checked = checked; }
        public BigDecimal getRatio() { return ratio; }
        public void setRatio(BigDecimal ratio) { this.ratio = ratio; }
    }

    public static class DiffRow {
        private String assetId;
        private String assetNo;
        private String assetName;
        private String diffType;

        public String getAssetId() { return assetId; }
        public void setAssetId(String assetId) { this.assetId = assetId; }
        public String getAssetNo() { return assetNo; }
        public void setAssetNo(String assetNo) { this.assetNo = assetNo; }
        public String getAssetName() { return assetName; }
        public void setAssetName(String assetName) { this.assetName = assetName; }
        public String getDiffType() { return diffType; }
        public void setDiffType(String diffType) { this.diffType = diffType; }
    }

    public static class LocationRow {
        private String assetId;
        private String assetNo;
        private String assetName;
        private String planLocation;
        private String actualLocation;

        public String getAssetId() { return assetId; }
        public void setAssetId(String assetId) { this.assetId = assetId; }
        public String getAssetNo() { return assetNo; }
        public void setAssetNo(String assetNo) { this.assetNo = assetNo; }
        public String getAssetName() { return assetName; }
        public void setAssetName(String assetName) { this.assetName = assetName; }
        public String getPlanLocation() { return planLocation; }
        public void setPlanLocation(String planLocation) { this.planLocation = planLocation; }
        public String getActualLocation() { return actualLocation; }
        public void setActualLocation(String actualLocation) { this.actualLocation = actualLocation; }
    }

    /** F0-1 Webhook 推送结果（管理端点手动触发）。 */
    public static class WebhookResultVO {
        private int total;
        private int success;
        private int failed;

        public int getTotal() { return total; }
        public void setTotal(int total) { this.total = total; }
        public int getSuccess() { return success; }
        public void setSuccess(int success) { this.success = success; }
        public int getFailed() { return failed; }
        public void setFailed(int failed) { this.failed = failed; }
    }

    /** F0-1 调用审计查询用的简单键值。 */
    public record OpenLogDTO(String accessKey, String startTime, String endTime) {}

    /** 通用批量结果。 */
    public record BatchVO(int total, int success, int failed, Map<String, Object> detail) {}
}
