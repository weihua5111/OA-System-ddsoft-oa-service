package org.flowengine.application.oa.contract.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 合同统计DTO
 */
public class ContractStatDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** ID */
    private Integer id;

    /** 名称 */
    private String name;

    /** 数量 */
    private Integer num;

    /** 占比 */
    private Double percent;

    public ContractStatDTO() {}

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public Integer getNum() { return num; }
    public void setNum(Integer num) { this.num = num; }

    public Double getPercent() { return percent; }
    public void setPercent(Double percent) { this.percent = percent; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ContractStatDTO that = (ContractStatDTO) o;
        return Objects.equals(id, that.id) && Objects.equals(name, that.name);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, name);
    }

    @Override
    public String toString() {
        return "ContractStatDTO{" +
                "id=" + id +
                ", name='" + name + '\'' +
                ", num=" + num +
                ", percent=" + percent +
                '}';
    }
}
