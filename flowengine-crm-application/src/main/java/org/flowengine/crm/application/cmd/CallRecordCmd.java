package org.flowengine.crm.application.cmd;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 通话记录命令对象。
 * 20261026-chenweihua：只承载业务列，审计列（createBy/createTime/updateBy/updateTime/
 * delFlag/tenantId/version）由服务端维护，前端提交一律忽略。
 *
 * <p><b>通话时间由服务端兜底</b>：这一列是列表排序与「某段时间内打了多少通电话」统计的依据，
 * 缺了会让这条记录既排不到正确位置也进不了任何时段统计。
 */
@Data
public class CallRecordCmd {

    /** 主键，修改时必填 */
    private Long id;

    /** 通话编号，留空由服务端按雪花 id 生成 */
    private String callNo;

    /** 关联业务类型：lead / customer / opportunity / order */
    private String bizType;

    /** 关联业务对象 id */
    private Long bizId;

    /** 关联业务对象名称 */
    private String bizName;

    /** 主叫人 id（新增时以登录人为准） */
    private Long callerId;

    /** 主叫人姓名 */
    private String callerName;

    /** 被叫号码 */
    private String calleePhone;

    /** 呼叫方向：in 呼入 / out 呼出 */
    private String direction;

    /** 通话时长（秒） */
    private Integer duration;

    /** 接通状态：connected 已接通 / no_answer 未接通 */
    private String status;

    /** 录音地址 */
    private String recordUrl;

    /** 通话时间 */
    private LocalDateTime callTime;

    /** 归属部门 */
    private Long deptId;

    /** 备注 */
    private String remark;
}
