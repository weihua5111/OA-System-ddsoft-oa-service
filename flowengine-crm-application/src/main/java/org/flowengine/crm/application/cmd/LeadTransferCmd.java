package org.flowengine.crm.application.cmd;

import lombok.Data;

import java.io.Serializable;

/**
 * 销售线索转移入参（契约 §4.2 POST /crm/lead/{id}/transfer）。
 * 20261026-chenweihua：线索表没有 dept_name 列，故只带 deptId；
 * 转移原因同样只落日志。
 */
@Data
public class LeadTransferCmd implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long ownerId;

    private String ownerName;

    private Long deptId;

    /** 转移原因；线索表没有对应列，仅落日志供事后追溯 */
    private String reason;
}
