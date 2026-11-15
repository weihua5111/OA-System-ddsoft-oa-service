package org.flowengine.indicator.domain.model;

import lombok.Data;

/**
 * 20261115-chenweihua
 * 写操作审计留痕条目（ind_ops_log）。任务书 §7.4：21 个写端点全部留痕，
 * 前后快照以 JSON 文本存储；用户/部门/IP 由应用层从登录态与请求上下文采集。
 */
@Data
public class IndOpsLogEntry {

    private Long userId;

    private String userName;

    private String dept;

    /** 中文动作名（如「新建指标」「工单流转」） */
    private String action;

    /** 对象类型（如 indicator/alertRule/ticket） */
    private String objectType;

    private String objectId;

    private String beforeJson;

    private String afterJson;

    private String ip;
}