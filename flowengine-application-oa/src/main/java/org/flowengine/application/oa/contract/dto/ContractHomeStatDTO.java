package org.flowengine.application.oa.contract.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 合同首页统计DTO
 */
public class ContractHomeStatDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 我创建的 */
    private Integer myCreate;

    /** 草送 */
    private Integer caosong;

    /** 参与 */
    private Integer canyu;

    /** 待签 */
    private Integer jiangdaoqi;

    /** 风险 */
    private Integer fengxian;

    /** 归档 */
    private Integer guidang;

    public ContractHomeStatDTO() {}

    public Integer getMyCreate() { return myCreate; }
    public void setMyCreate(Integer myCreate) { this.myCreate = myCreate; }

    public Integer getCaoSong() { return caosong; }
    public void setCaoSong(Integer caosong) { this.caosong = caosong; }

    public Integer getCanYu() { return canyu; }
    public void setCanYu(Integer canyu) { this.canyu = canyu; }

    public Integer getJiangDaoQi() { return jiangdaoqi; }
    public void setJiangDaoQi(Integer jiangdaoqi) { this.jiangdaoqi = jiangdaoqi; }

    public Integer getFengXian() { return fengxian; }
    public void setFengXian(Integer fengxian) { this.fengxian = fengxian; }

    public Integer getGuiDang() { return guidang; }
    public void setGuiDang(Integer guidang) { this.guidang = guidang; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ContractHomeStatDTO that = (ContractHomeStatDTO) o;
        return Objects.equals(myCreate, that.myCreate) && Objects.equals(caosong, that.caosong);
    }

    @Override
    public int hashCode() {
        return Objects.hash(myCreate, caosong);
    }

    @Override
    public String toString() {
        return "ContractHomeStatDTO{" +
                "myCreate=" + myCreate +
                ", caosong=" + caosong +
                ", canyu=" + canyu +
                '}';
    }
}
