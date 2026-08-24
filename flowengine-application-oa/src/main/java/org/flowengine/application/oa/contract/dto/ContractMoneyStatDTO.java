package org.flowengine.application.oa.contract.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 合同金额统计DTO
 */
public class ContractMoneyStatDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 待收款 */
    private Double daishou;

    /** 已收款 */
    private Double yishou;

    /** 待付款 */
    private Double daifu;

    /** 已付款 */
    private Double yifu;

    /** 本季度 */
    private Double quarter;

    public ContractMoneyStatDTO() {}

    public Double getDaishou() { return daishou; }
    public void setDaishou(Double daishou) { this.daishou = daishou; }

    public Double getYishou() { return yishou; }
    public void setYishou(Double yishou) { this.yishou = yishou; }

    public Double getDaifu() { return daifu; }
    public void setDaifu(Double daifu) { this.daifu = daifu; }

    public Double getYifu() { return yifu; }
    public void setYifu(Double yifu) { this.yifu = yifu; }

    public Double getQuarter() { return quarter; }
    public void setQuarter(Double quarter) { this.quarter = quarter; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ContractMoneyStatDTO that = (ContractMoneyStatDTO) o;
        return Objects.equals(daishou, that.daishou) && Objects.equals(yishou, that.yishou);
    }

    @Override
    public int hashCode() {
        return Objects.hash(daishou, yishou);
    }

    @Override
    public String toString() {
        return "ContractMoneyStatDTO{" +
                "daishou=" + daishou +
                ", yishou=" + yishou +
                ", daifu=" + daifu +
                ", yifu=" + yifu +
                '}';
    }
}
