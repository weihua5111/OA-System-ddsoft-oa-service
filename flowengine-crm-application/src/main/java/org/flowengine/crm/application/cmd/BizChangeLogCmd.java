package org.flowengine.crm.application.cmd;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 业务变更流水命令对象。
 *
 * <p>20261030-chenweihua（BP-09）：写流水的地方有好几个（订单转移、商机转移、
 * 客户归属变更、客户资料修改），每次都手搓十个字段太啰嗦，
 * 用一个命令对象把「这次变更是什么」一次说清楚。
 */
@Data
public class BizChangeLogCmd {

    /** 业务对象类型：customer / lead / contact / opportunity / order */
    private String bizType;

    /** 业务对象主键 */
    private Long bizId;

    /** 业务对象名称（冗余，列表直接显示） */
    private String bizName;

    /** 变更类型：transfer / owner_change / field_change / followup / create / other */
    private String changeType;

    /** 变更的字段名（资料变更时填，如 ownerName） */
    private String changeField;

    /** 变更前的值（文本化） */
    private String oldValue;

    /** 变更后的值（文本化） */
    private String newValue;

    /** 变更原因（转移时必填） */
    private String reason;

    /** 操作人 */
    private Long operatorId;

    /** 操作人姓名（冗余） */
    private String operatorName;

    /** 操作人部门 */
    private Long deptId;

    /** 变更时间；不传时由服务端取当前时间 */
    private LocalDateTime changeTime;
}
