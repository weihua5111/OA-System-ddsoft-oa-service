package org.flowengine.application.oa.contract.dto;

import jakarta.validation.constraints.NotBlank;
import java.io.Serializable;
import java.util.Objects;

/**
 * 合同计划DTO
 */
public class ContractPlanDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 计划ID */
    private String id;

    /** 合同ID */
    private String contractId;

    /** 计划名称 */
    @NotBlank(message = "计划名称不能为空")
    private String planName;

    /** 计划类型 */
    private String planType;

    /** 开始日期 */
    private String startDate;

    /** 结束日期 */
    private String endDate;

    /** 状态 */
    private String status;

    /** 负责人 */
    private String responsible;

    /** 备注 */
    private String remark;

    /** 进度 */
    private Integer progress;

    public ContractPlanDTO() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getContractId() { return contractId; }
    public void setContractId(String contractId) { this.contractId = contractId; }

    public String getPlanName() { return planName; }
    public void setPlanName(String planName) { this.planName = planName; }

    public String getPlanType() { return planType; }
    public void setPlanType(String planType) { this.planType = planType; }

    public String getStartDate() { return startDate; }
    public void setStartDate(String startDate) { this.startDate = startDate; }

    public String getEndDate() { return endDate; }
    public void setEndDate(String endDate) { this.endDate = endDate; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getResponsible() { return responsible; }
    public void setResponsible(String responsible) { this.responsible = responsible; }

    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }

    public Integer getProgress() { return progress; }
    public void setProgress(Integer progress) { this.progress = progress; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ContractPlanDTO that = (ContractPlanDTO) o;
        return Objects.equals(id, that.id) && Objects.equals(planName, that.planName);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, planName);
    }

    @Override
    public String toString() {
        return "ContractPlanDTO{" +
                "id='" + id + '\'' +
                ", planName='" + planName + '\'' +
                ", status='" + status + '\'' +
                ", progress=" + progress +
                '}';
    }
}
