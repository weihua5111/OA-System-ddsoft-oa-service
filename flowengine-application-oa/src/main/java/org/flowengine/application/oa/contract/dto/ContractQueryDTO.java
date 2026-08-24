package org.flowengine.application.oa.contract.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 合同查询DTO
 */
public class ContractQueryDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 页码 */
    private Integer pageNo = 1;

    /** 每页条数 */
    private Integer pageSize = 20;

    /** 关键词搜索 */
    private String keyword;

    /** 合同名称 */
    private String name;

    /** 状态 */
    private String status;

    /** 类型 */
    private Integer type;

    /** 付款类型 */
    private Integer paymentType;

    /** 负责人姓名 */
    private String principalName;

    /** 负责人部门 */
    private String principalOffice;

    /** 负责人岗位 */
    private String principalPost;

    /** 签署开始时间 */
    private String startSignTime;

    /** 签署结束时间 */
    private String endSignTime;

    /** 签署年份 */
    private String signYear;

    /** 签署月份 */
    private String signMonth;

    public ContractQueryDTO() {}

    public Integer getPageNo() { return pageNo; }
    public void setPageNo(Integer pageNo) { this.pageNo = pageNo; }

    public Integer getPageSize() { return pageSize; }
    public void setPageSize(Integer pageSize) { this.pageSize = pageSize; }

    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Integer getType() { return type; }
    public void setType(Integer type) { this.type = type; }

    public Integer getPaymentType() { return paymentType; }
    public void setPaymentType(Integer paymentType) { this.paymentType = paymentType; }

    public String getPrincipalName() { return principalName; }
    public void setPrincipalName(String principalName) { this.principalName = principalName; }

    public String getPrincipalOffice() { return principalOffice; }
    public void setPrincipalOffice(String principalOffice) { this.principalOffice = principalOffice; }

    public String getPrincipalPost() { return principalPost; }
    public void setPrincipalPost(String principalPost) { this.principalPost = principalPost; }

    public String getStartSignTime() { return startSignTime; }
    public void setStartSignTime(String startSignTime) { this.startSignTime = startSignTime; }

    public String getEndSignTime() { return endSignTime; }
    public void setEndSignTime(String endSignTime) { this.endSignTime = endSignTime; }

    public String getSignYear() { return signYear; }
    public void setSignYear(String signYear) { this.signYear = signYear; }

    public String getSignMonth() { return signMonth; }
    public void setSignMonth(String signMonth) { this.signMonth = signMonth; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ContractQueryDTO that = (ContractQueryDTO) o;
        return Objects.equals(pageNo, that.pageNo) &&
                Objects.equals(pageSize, that.pageSize) &&
                Objects.equals(keyword, that.keyword);
    }

    @Override
    public int hashCode() {
        return Objects.hash(pageNo, pageSize, keyword);
    }

    @Override
    public String toString() {
        return "ContractQueryDTO{" +
                "pageNo=" + pageNo +
                ", pageSize=" + pageSize +
                ", keyword='" + keyword + '\'' +
                ", name='" + name + '\'' +
                ", status='" + status + '\'' +
                '}';
    }
}
