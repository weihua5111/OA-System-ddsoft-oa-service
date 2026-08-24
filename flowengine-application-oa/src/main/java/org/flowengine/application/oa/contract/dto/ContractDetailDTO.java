package org.flowengine.application.oa.contract.dto;

import java.io.Serializable;
import java.util.List;
import java.util.Objects;

/**
 * 合同详情DTO
 */
public class ContractDetailDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String id;
    private String contractNo;
    private String title;
    private String name;
    private String content;
    private String important;
    private String remarks;
    private Integer type;
    private String typeName;
    private Integer paymentType;
    private String paymentTypeName;
    private String signStatus;
    private String signStatusName;
    private String status;
    private Double amount;
    private Double contractMoney;
    private Double payment;
    private Double gathering;
    private String startTime;
    private String endTime;
    private String autoTime;
    private String signTime;
    private String signDate;
    private String expireDate;
    private String partyA;
    private String partyB;
    private String partyC;
    private String partyD;
    private String principal;
    private String principalName;
    private String principalImage;
    private List<ContractMemberDTO> contractMember;
    private List<ContractCCPersonDTO> cCpersonnel;
    private List<ContractFileDTO> fileList;
    private String reminder;
    private Integer beforeDay;
    private String beforeCautionMember;
    private String beforeNum;
    private String out;
    private String outCautionMember;
    private String outNum;
    private String quality;
    private Integer qualityCount;
    private String qualityUnit;
    private String qualityStartDate;
    private Integer qualityNum;
    private String qualityMember;
    private String receipt;
    private String verification;
    private String belongProject;
    private String belongProjectName;
    private String parentId;
    private List<ContractDetailDTO> subclassList;
    private String related;
    private String purchase;
    private List<PaymentPlanDTO> paymentPlanList;
    private String createBy;
    private String createByName;
    private String createTime;
    private String updateTime;

    public ContractDetailDTO() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getContractNo() { return contractNo; }
    public void setContractNo(String contractNo) { this.contractNo = contractNo; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }

    public String getImportant() { return important; }
    public void setImportant(String important) { this.important = important; }

    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }

    public Integer getType() { return type; }
    public void setType(Integer type) { this.type = type; }

    public String getTypeName() { return typeName; }
    public void setTypeName(String typeName) { this.typeName = typeName; }

    public Integer getPaymentType() { return paymentType; }
    public void setPaymentType(Integer paymentType) { this.paymentType = paymentType; }

    public String getPaymentTypeName() { return paymentTypeName; }
    public void setPaymentTypeName(String paymentTypeName) { this.paymentTypeName = paymentTypeName; }

    public String getSignStatus() { return signStatus; }
    public void setSignStatus(String signStatus) { this.signStatus = signStatus; }

    public String getSignStatusName() { return signStatusName; }
    public void setSignStatusName(String signStatusName) { this.signStatusName = signStatusName; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Double getAmount() { return amount; }
    public void setAmount(Double amount) { this.amount = amount; }

    public Double getContractMoney() { return contractMoney; }
    public void setContractMoney(Double contractMoney) { this.contractMoney = contractMoney; }

    public Double getPayment() { return payment; }
    public void setPayment(Double payment) { this.payment = payment; }

    public Double getGathering() { return gathering; }
    public void setGathering(Double gathering) { this.gathering = gathering; }

    public String getStartTime() { return startTime; }
    public void setStartTime(String startTime) { this.startTime = startTime; }

    public String getEndTime() { return endTime; }
    public void setEndTime(String endTime) { this.endTime = endTime; }

    public String getAutoTime() { return autoTime; }
    public void setAutoTime(String autoTime) { this.autoTime = autoTime; }

    public String getSignTime() { return signTime; }
    public void setSignTime(String signTime) { this.signTime = signTime; }

    public String getSignDate() { return signDate; }
    public void setSignDate(String signDate) { this.signDate = signDate; }

    public String getExpireDate() { return expireDate; }
    public void setExpireDate(String expireDate) { this.expireDate = expireDate; }

    public String getPartyA() { return partyA; }
    public void setPartyA(String partyA) { this.partyA = partyA; }

    public String getPartyB() { return partyB; }
    public void setPartyB(String partyB) { this.partyB = partyB; }

    public String getPartyC() { return partyC; }
    public void setPartyC(String partyC) { this.partyC = partyC; }

    public String getPartyD() { return partyD; }
    public void setPartyD(String partyD) { this.partyD = partyD; }

    public String getPrincipal() { return principal; }
    public void setPrincipal(String principal) { this.principal = principal; }

    public String getPrincipalName() { return principalName; }
    public void setPrincipalName(String principalName) { this.principalName = principalName; }

    public String getPrincipalImage() { return principalImage; }
    public void setPrincipalImage(String principalImage) { this.principalImage = principalImage; }

    public List<ContractMemberDTO> getContractMember() { return contractMember; }
    public void setContractMember(List<ContractMemberDTO> contractMember) { this.contractMember = contractMember; }

    public List<ContractCCPersonDTO> getcCpersonnel() { return cCpersonnel; }
    public void setcCpersonnel(List<ContractCCPersonDTO> cCpersonnel) { this.cCpersonnel = cCpersonnel; }

    public List<ContractFileDTO> getFileList() { return fileList; }
    public void setFileList(List<ContractFileDTO> fileList) { this.fileList = fileList; }

    public String getReminder() { return reminder; }
    public void setReminder(String reminder) { this.reminder = reminder; }

    public Integer getBeforeDay() { return beforeDay; }
    public void setBeforeDay(Integer beforeDay) { this.beforeDay = beforeDay; }

    public String getBeforeCautionMember() { return beforeCautionMember; }
    public void setBeforeCautionMember(String beforeCautionMember) { this.beforeCautionMember = beforeCautionMember; }

    public String getBeforeNum() { return beforeNum; }
    public void setBeforeNum(String beforeNum) { this.beforeNum = beforeNum; }

    public String getOut() { return out; }
    public void setOut(String out) { this.out = out; }

    public String getOutCautionMember() { return outCautionMember; }
    public void setOutCautionMember(String outCautionMember) { this.outCautionMember = outCautionMember; }

    public String getOutNum() { return outNum; }
    public void setOutNum(String outNum) { this.outNum = outNum; }

    public String getQuality() { return quality; }
    public void setQuality(String quality) { this.quality = quality; }

    public Integer getQualityCount() { return qualityCount; }
    public void setQualityCount(Integer qualityCount) { this.qualityCount = qualityCount; }

    public String getQualityUnit() { return qualityUnit; }
    public void setQualityUnit(String qualityUnit) { this.qualityUnit = qualityUnit; }

    public String getQualityStartDate() { return qualityStartDate; }
    public void setQualityStartDate(String qualityStartDate) { this.qualityStartDate = qualityStartDate; }

    public Integer getQualityNum() { return qualityNum; }
    public void setQualityNum(Integer qualityNum) { this.qualityNum = qualityNum; }

    public String getQualityMember() { return qualityMember; }
    public void setQualityMember(String qualityMember) { this.qualityMember = qualityMember; }

    public String getReceipt() { return receipt; }
    public void setReceipt(String receipt) { this.receipt = receipt; }

    public String getVerification() { return verification; }
    public void setVerification(String verification) { this.verification = verification; }

    public String getBelongProject() { return belongProject; }
    public void setBelongProject(String belongProject) { this.belongProject = belongProject; }

    public String getBelongProjectName() { return belongProjectName; }
    public void setBelongProjectName(String belongProjectName) { this.belongProjectName = belongProjectName; }

    public String getParentId() { return parentId; }
    public void setParentId(String parentId) { this.parentId = parentId; }

    public List<ContractDetailDTO> getSubclassList() { return subclassList; }
    public void setSubclassList(List<ContractDetailDTO> subclassList) { this.subclassList = subclassList; }

    public String getRelated() { return related; }
    public void setRelated(String related) { this.related = related; }

    public String getPurchase() { return purchase; }
    public void setPurchase(String purchase) { this.purchase = purchase; }

    public List<PaymentPlanDTO> getPaymentPlanList() { return paymentPlanList; }
    public void setPaymentPlanList(List<PaymentPlanDTO> paymentPlanList) { this.paymentPlanList = paymentPlanList; }

    public String getCreateBy() { return createBy; }
    public void setCreateBy(String createBy) { this.createBy = createBy; }

    public String getCreateByName() { return createByName; }
    public void setCreateByName(String createByName) { this.createByName = createByName; }

    public String getCreateTime() { return createTime; }
    public void setCreateTime(String createTime) { this.createTime = createTime; }

    public String getUpdateTime() { return updateTime; }
    public void setUpdateTime(String updateTime) { this.updateTime = updateTime; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ContractDetailDTO that = (ContractDetailDTO) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "ContractDetailDTO{" +
                "id='" + id + '\'' +
                ", title='" + title + '\'' +
                ", amount=" + amount +
                ", status='" + status + '\'' +
                '}';
    }
}
