package org.flowengine.crm.application.cmd;

import lombok.Data;

import java.io.Serializable;

/**
 * 客户转移入参（契约 §4.1 POST /crm/customer/{id}/transfer）。
 * 20261026-chenweihua：ownerName/deptName 冗余随归属一起落库 ——
 * 客户列表要显示「谁负责」，每次回查用户表就是 N+1。
 */
@Data
public class CustomerTransferCmd implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long ownerId;

    private String ownerName;

    private Long deptId;

    private String deptName;

    /** 转移原因；客户表没有对应列，仅落日志供事后追溯 */
    private String reason;
}
