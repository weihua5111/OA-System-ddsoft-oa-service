package org.flowengine.crm.application.cmd;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 客户批量编辑入参（契约 §4.1 POST /crm/customer/batch）。
 * 20261026-chenweihua：patch 复用 CustomerCmd，语义是「只有非空字段才覆盖」——
 * 批量编辑的典型场景是「把这一批客户的星级都改成 4」，若按整行覆盖会把没传的字段清空。
 */
@Data
public class CustomerBatchCmd implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 待批量编辑的客户主键集合 */
    private List<Long> ids;

    /** 待批量应用的字段补丁，只有非空字段会覆盖原值 */
    private CustomerCmd patch;
}
