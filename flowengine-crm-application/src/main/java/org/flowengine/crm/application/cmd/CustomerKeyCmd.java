package org.flowengine.crm.application.cmd;

import lombok.Data;

import java.io.Serializable;

/**
 * 设为重点客户入参（契约 §4.1 POST /crm/customer/{id}/key）。
 * 20261026-chenweihua：isKey 用 char(1) 的 '0'/'1' 承载，与库列一致，
 * 避免同一个字段在库里是 '0'、在接口上是 false 造成的两套真假判断。
 */
@Data
public class CustomerKeyCmd implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 1 重点客户 / 0 非重点客户 */
    private Boolean isKey;
}
