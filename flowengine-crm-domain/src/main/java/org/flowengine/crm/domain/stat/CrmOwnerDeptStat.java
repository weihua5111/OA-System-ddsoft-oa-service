package org.flowengine.crm.domain.stat;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 成员与部门的对应关系。
 * 20261026-chenweihua：单独一个对象承载这层关系，是因为商机表与订单表只冗余了部门 id，
 * 部门名只有客户表有 —— 这层映射只能单独取一次再按人合并，
 * 塞进业绩行里会让「排名行」的形状随数据源变化。
 */
@Data
public class CrmOwnerDeptStat implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 归属人 id */
    private Long ownerId;

    /** 部门名称 */
    private String deptName;
}
