package org.flowengine.application.oa.market.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 订单查询DTO
 *
 * @author 陈伟华
 */
public class OrderQueryDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Integer pageNo = 1;
    private Integer pageSize = 20;
    private String orderNo;
    private String productName;
    private String customerName;
    private String customerPhone;
    private Integer status;
    private Integer payStatus;
    private String startTime;
    private String endTime;
    /**
     * ⚠️ 20261029-S-7安全审计标注：本字段可由请求体直接传入（@RequestBody 反序列化），
     * 而当前 service 层并不消费它——这是一个「将来接上就中招」的信任陷阱：
     * 一旦有代码把 query.getCurrentUserId() 当登录身份用于数据过滤/归属，
     * 即等于身份由客户端自报（水平越权）。本仓硬约束：用户身份一律 LoginHelper.getUserId()。
     * 若确需按当前用户过滤，请在 service 层用 LoginHelper 取值，不要读本字段。
     */
    private Long currentUserId;

    public OrderQueryDTO() {}

    public Integer getPageNo() { return pageNo; }
    public void setPageNo(Integer pageNo) { this.pageNo = pageNo; }

    public Integer getPageSize() { return pageSize; }
    public void setPageSize(Integer pageSize) { this.pageSize = pageSize; }

    public String getOrderNo() { return orderNo; }
    public void setOrderNo(String orderNo) { this.orderNo = orderNo; }

    public String getProductName() { return productName; }
    public void setProductName(String productName) { this.productName = productName; }

    public String getCustomerName() { return customerName; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }

    public String getCustomerPhone() { return customerPhone; }
    public void setCustomerPhone(String customerPhone) { this.customerPhone = customerPhone; }

    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }

    public Integer getPayStatus() { return payStatus; }
    public void setPayStatus(Integer payStatus) { this.payStatus = payStatus; }

    public String getStartTime() { return startTime; }
    public void setStartTime(String startTime) { this.startTime = startTime; }

    public String getEndTime() { return endTime; }
    public void setEndTime(String endTime) { this.endTime = endTime; }

    public Long getCurrentUserId() { return currentUserId; }
    public void setCurrentUserId(Long currentUserId) { this.currentUserId = currentUserId; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        OrderQueryDTO that = (OrderQueryDTO) o;
        return Objects.equals(pageNo, that.pageNo) &&
                Objects.equals(pageSize, that.pageSize) &&
                Objects.equals(orderNo, that.orderNo) &&
                Objects.equals(productName, that.productName) &&
                Objects.equals(customerName, that.customerName) &&
                Objects.equals(customerPhone, that.customerPhone) &&
                Objects.equals(status, that.status) &&
                Objects.equals(payStatus, that.payStatus) &&
                Objects.equals(startTime, that.startTime) &&
                Objects.equals(endTime, that.endTime) &&
                Objects.equals(currentUserId, that.currentUserId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(pageNo, pageSize, orderNo, productName, customerName,
                customerPhone, status, payStatus, startTime, endTime, currentUserId);
    }

    @Override
    public String toString() {
        return "OrderQueryDTO{" +
                "pageNo=" + pageNo +
                ", pageSize=" + pageSize +
                ", orderNo='" + orderNo + '\'' +
                ", productName='" + productName + '\'' +
                ", customerName='" + customerName + '\'' +
                ", customerPhone='" + customerPhone + '\'' +
                ", status=" + status +
                ", payStatus=" + payStatus +
                ", startTime='" + startTime + '\'' +
                ", endTime='" + endTime + '\'' +
                ", currentUserId=" + currentUserId +
                '}';
    }
}
