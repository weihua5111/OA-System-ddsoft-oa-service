package org.flowengine.application.oa.market.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 订单核销DTO
 *
 * @author 陈伟华
 */
public class OrderWriteoffDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 核销码 */
    private String writeoffCode;

    public OrderWriteoffDTO() {}

    public String getWriteoffCode() { return writeoffCode; }
    public void setWriteoffCode(String writeoffCode) { this.writeoffCode = writeoffCode; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        OrderWriteoffDTO that = (OrderWriteoffDTO) o;
        return Objects.equals(writeoffCode, that.writeoffCode);
    }

    @Override
    public int hashCode() {
        return Objects.hash(writeoffCode);
    }

    @Override
    public String toString() {
        return "OrderWriteoffDTO{" +
                "writeoffCode='" + writeoffCode + '\'' +
                '}';
    }
}
