package org.flowengine.application.oa.contract.dto;

import jakarta.validation.constraints.NotBlank;
import java.io.Serializable;
import java.util.List;
import java.util.Objects;

/**
 * 合同创建DTO
 */
public class ContractCreateDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 合同ID（更新时使用） */
    private String id;

    /** 合同编号 */
    private String contractNo;

    /** 合同标题 */
    @NotBlank(message = "合同标题不能为空")
    private String title;

    /** 合同名称 */
    private String name;

    /** 合同内容 */
    private String content;

    /** 重要性 */
    private String important;

    /** 备注 */
    private String remarks;

    /** 合同类型(1-正式合同 2-临时合同 3-编外合同) */
    private Integer type;

    /** 付款类型(1-收款 2-付款) */
    private Integer paymentType;

    /** 签署时间 */
    private String signTime;

    /** 签署日期 */
    private String signDate;

    /** 采购订单 */
    private String purchase;

    /** 开始时间 */
    private String startTime;

    /** 结束时间 */
    private String endTime;

    /** 自动到期时间 */
    private String autoTime;

    /** 合同金额 */
    private Double contractMoney;

    /** 负责人ID */
    private String principal;

    /** 合同成员 */
    private List<ContractMemberCreateDTO> contractMember;

    /** 抄送人 */
    private List<ContractCCPersonCreateDTO> cCpersonnel;

    /** 所属项目 */
    private String belongProject;

    /** 父合同ID */
    private String parentId;

    /** 关联合同 */
    private String related;

    /** 甲方 */
    private String partyA;

    /** 乙方 */
    private String partyB;

    /** 丙方 */
    private String partyC;

    /** 丁方 */
    private String partyD;

    /** 附件列表 */
    private List<FileCreateDTO> fileList;

    /** 提醒设置 */
    private String reminder;

    /** 提前天数 */
    private Integer beforeDay;

    /** 提前提醒人 */
    private String beforeCautionMember;

    /** 提前提醒次数 */
    private String beforeNum;

    /** 到期设置 */
    private String out;

    /** 到期提醒人 */
    private String outCautionMember;

    /** 到期提醒次数 */
    private String outNum;

    /** 质量标准 */
    private String quality;

    /** 质量数量 */
    private Integer qualityCount;

    /** 质量单位 */
    private String qualityUnit;

    /** 质量开始日期 */
    private String qualityStartDate;

    /** 质量数量(别名) */
    private Integer qualityNum;

    /** 质量负责人 */
    private String qualityMember;

    /** 验收标准 */
    private String receipt;

    /** 结算方式 */
    private String verification;

    public ContractCreateDTO() {}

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

    public Integer getPaymentType() { return paymentType; }
    public void setPaymentType(Integer paymentType) { this.paymentType = paymentType; }

    public String getSignTime() { return signTime; }
    public void setSignTime(String signTime) { this.signTime = signTime; }

    public String getSignDate() { return signDate; }
    public void setSignDate(String signDate) { this.signDate = signDate; }

    public String getPurchase() { return purchase; }
    public void setPurchase(String purchase) { this.purchase = purchase; }

    public String getStartTime() { return startTime; }
    public void setStartTime(String startTime) { this.startTime = startTime; }

    public String getEndTime() { return endTime; }
    public void setEndTime(String endTime) { this.endTime = endTime; }

    public String getAutoTime() { return autoTime; }
    public void setAutoTime(String autoTime) { this.autoTime = autoTime; }

    public Double getContractMoney() { return contractMoney; }
    public void setContractMoney(Double contractMoney) { this.contractMoney = contractMoney; }

    public String getPrincipal() { return principal; }
    public void setPrincipal(String principal) { this.principal = principal; }

    public List<ContractMemberCreateDTO> getContractMember() { return contractMember; }
    public void setContractMember(List<ContractMemberCreateDTO> contractMember) { this.contractMember = contractMember; }

    public List<ContractCCPersonCreateDTO> getcCpersonnel() { return cCpersonnel; }
    public void setcCpersonnel(List<ContractCCPersonCreateDTO> cCpersonnel) { this.cCpersonnel = cCpersonnel; }

    public String getBelongProject() { return belongProject; }
    public void setBelongProject(String belongProject) { this.belongProject = belongProject; }

    public String getParentId() { return parentId; }
    public void setParentId(String parentId) { this.parentId = parentId; }

    public String getRelated() { return related; }
    public void setRelated(String related) { this.related = related; }

    public String getPartyA() { return partyA; }
    public void setPartyA(String partyA) { this.partyA = partyA; }

    public String getPartyB() { return partyB; }
    public void setPartyB(String partyB) { this.partyB = partyB; }

    public String getPartyC() { return partyC; }
    public void setPartyC(String partyC) { this.partyC = partyC; }

    public String getPartyD() { return partyD; }
    public void setPartyD(String partyD) { this.partyD = partyD; }

    public List<FileCreateDTO> getFileList() { return fileList; }
    public void setFileList(List<FileCreateDTO> fileList) { this.fileList = fileList; }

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

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ContractCreateDTO that = (ContractCreateDTO) o;
        return Objects.equals(id, that.id) && Objects.equals(title, that.title);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, title);
    }

    @Override
    public String toString() {
        return "ContractCreateDTO{" +
                "id='" + id + '\'' +
                ", title='" + title + '\'' +
                ", type=" + type +
                ", contractMoney=" + contractMoney +
                '}';
    }

    /**
     * 合同成员创建DTO
     */
    public static class ContractMemberCreateDTO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String userId;
        private Integer type;

        public ContractMemberCreateDTO() {}

        public String getUserId() { return userId; }
        public void setUserId(String userId) { this.userId = userId; }

        public Integer getType() { return type; }
        public void setType(Integer type) { this.type = type; }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            ContractMemberCreateDTO that = (ContractMemberCreateDTO) o;
            return Objects.equals(userId, that.userId);
        }

        @Override
        public int hashCode() { return Objects.hash(userId); }

        @Override
        public String toString() { return "ContractMemberCreateDTO{userId='" + userId + "', type=" + type + '}'; }
    }

    /**
     * 合同抄送人创建DTO
     */
    public static class ContractCCPersonCreateDTO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String userId;
        private Integer type;

        public ContractCCPersonCreateDTO() {}

        public String getUserId() { return userId; }
        public void setUserId(String userId) { this.userId = userId; }

        public Integer getType() { return type; }
        public void setType(Integer type) { this.type = type; }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            ContractCCPersonCreateDTO that = (ContractCCPersonCreateDTO) o;
            return Objects.equals(userId, that.userId);
        }

        @Override
        public int hashCode() { return Objects.hash(userId); }

        @Override
        public String toString() { return "ContractCCPersonCreateDTO{userId='" + userId + "'}"; }
    }

    /**
     * 文件创建DTO
     */
    public static class FileCreateDTO implements Serializable {
        private static final long serialVersionUID = 1L;
        private String fileName;
        private String filePath;

        public FileCreateDTO() {}

        public String getFileName() { return fileName; }
        public void setFileName(String fileName) { this.fileName = fileName; }

        public String getFilePath() { return filePath; }
        public void setFilePath(String filePath) { this.filePath = filePath; }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            FileCreateDTO that = (FileCreateDTO) o;
            return Objects.equals(fileName, that.fileName);
        }

        @Override
        public int hashCode() { return Objects.hash(fileName); }

        @Override
        public String toString() { return "FileCreateDTO{fileName='" + fileName + "'}"; }
    }
}
