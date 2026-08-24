package org.flowengine.application.oa.contract.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 合同健康度DTO
 */
public class ContractHealthDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 名称 */
    private String name;

    /** 数量 */
    private Integer num;

    public ContractHealthDTO() {}

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public Integer getNum() { return num; }
    public void setNum(Integer num) { this.num = num; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ContractHealthDTO that = (ContractHealthDTO) o;
        return Objects.equals(name, that.name) && Objects.equals(num, that.num);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, num);
    }

    @Override
    public String toString() {
        return "ContractHealthDTO{" +
                "name='" + name + '\'' +
                ", num=" + num +
                '}';
    }
}
