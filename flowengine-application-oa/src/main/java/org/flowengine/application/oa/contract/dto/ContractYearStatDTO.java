package org.flowengine.application.oa.contract.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 年度合同量统计DTO
 */
public class ContractYearStatDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 年份 */
    private String year;

    /** 月度数量(1-12月) */
    private Integer[] month;

    public ContractYearStatDTO() {}

    public String getYear() { return year; }
    public void setYear(String year) { this.year = year; }

    public Integer[] getMonth() { return month; }
    public void setMonth(Integer[] month) { this.month = month; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ContractYearStatDTO that = (ContractYearStatDTO) o;
        return Objects.equals(year, that.year);
    }

    @Override
    public int hashCode() {
        return Objects.hash(year);
    }

    @Override
    public String toString() {
        return "ContractYearStatDTO{" +
                "year='" + year + '\'' +
                '}';
    }
}
