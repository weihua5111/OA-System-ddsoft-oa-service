package org.flowengine.application.oa.contract.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 付款计划DTO
 *
 * @author 陈伟华
 */
public class PaymentPlanDTO implements Serializable {

    private static final long serialVersionUID = 1L;
    private String id;
    private String contractId;
    private Integer totalBatch;
    private Integer currentBatch;
    private Double paymentRatio;
    private Double paymentAmount;
    private String paymentCondition;
    private String paymentMethod;
    private String acceptanceStandard;
    private String settlementMethod;
    private String accountPeriod;
    private String taskTime;
    private String paymentReminder;
    private String remark;
    private String status;
    private String statusName;

    public PaymentPlanDTO() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getContractId() { return contractId; }
    public void setContractId(String contractId) { this.contractId = contractId; }

    public Integer getTotalBatch() { return totalBatch; }
    public void setTotalBatch(Integer totalBatch) { this.totalBatch = totalBatch; }

    public Integer getCurrentBatch() { return currentBatch; }
    public void setCurrentBatch(Integer currentBatch) { this.currentBatch = currentBatch; }

    public Double getPaymentRatio() { return paymentRatio; }
    public void setPaymentRatio(Double paymentRatio) { this.paymentRatio = paymentRatio; }

    public Double getPaymentAmount() { return paymentAmount; }
    public void setPaymentAmount(Double paymentAmount) { this.paymentAmount = paymentAmount; }

    public String getPaymentCondition() { return paymentCondition; }
    public void setPaymentCondition(String paymentCondition) { this.paymentCondition = paymentCondition; }

    public String getPaymentMethod() { return paymentMethod; }
    public void setPaymentMethod(String paymentMethod) { this.paymentMethod = paymentMethod; }

    public String getAcceptanceStandard() { return acceptanceStandard; }
    public void setAcceptanceStandard(String acceptanceStandard) { this.acceptanceStandard = acceptanceStandard; }

    public String getSettlementMethod() { return settlementMethod; }
    public void setSettlementMethod(String settlementMethod) { this.settlementMethod = settlementMethod; }

    public String getAccountPeriod() { return accountPeriod; }
    public void setAccountPeriod(String accountPeriod) { this.accountPeriod = accountPeriod; }

    public String getTaskTime() { return taskTime; }
    public void setTaskTime(String taskTime) { this.taskTime = taskTime; }

    public String getPaymentReminder() { return paymentReminder; }
    public void setPaymentReminder(String paymentReminder) { this.paymentReminder = paymentReminder; }

    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getStatusName() { return statusName; }
    public void setStatusName(String statusName) { this.statusName = statusName; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        PaymentPlanDTO that = (PaymentPlanDTO) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() { return Objects.hash(id); }

    @Override
    public String toString() { return "PaymentPlanDTO{id='" + id + "', paymentAmount=" + paymentAmount + '}'; }
}
