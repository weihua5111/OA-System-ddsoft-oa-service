package org.flowengine.application.oa.market.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 价格状态修改DTO
 *
 * @author 陈伟华
 */
public class PriceStatusDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 价格ID */
    private Long id;

    /** 状态(0-下架 1-上架) */
    private Integer status;

    /** 变更原因 */
    private String changeReason;

    public PriceStatusDTO() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }

    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        PriceStatusDTO that = (PriceStatusDTO) o;
        return Objects.equals(id, that.id) &&
                Objects.equals(status, that.status) &&
                Objects.equals(changeReason, that.changeReason);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, status, changeReason);
    }

    @Override
    public String toString() {
        return "PriceStatusDTO{" +
                "id=" + id +
                ", status=" + status +
                ", changeReason='" + changeReason + '\'' +
                '}';
    }
}
