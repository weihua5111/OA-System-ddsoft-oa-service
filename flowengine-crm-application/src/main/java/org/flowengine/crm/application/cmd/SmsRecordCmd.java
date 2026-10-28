package org.flowengine.crm.application.cmd;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 短信记录命令对象。
 * 20261026-chenweihua：只承载业务列，审计列（createBy/createTime/updateBy/updateTime/
 * delFlag/tenantId/version）由服务端维护，前端提交一律忽略。
 *
 * <p><b>发送时间由服务端兜底</b>：这一列是列表排序与「某段时间发了多少条短信」统计的依据，
 * 缺了会让这条记录既排不到正确位置也进不了任何时段统计。
 */
@Data
public class SmsRecordCmd {

    /** 主键，修改时必填 */
    private Long id;

    /** 关联业务类型：lead / customer / opportunity / order */
    private String bizType;

    /** 关联业务对象 id */
    private Long bizId;

    /** 关联业务对象名称 */
    private String bizName;

    /** 接收号码 */
    private String receiverPhone;

    /** 短信正文 */
    private String content;

    /** 发送状态：sent 已发送 / failed 发送失败 */
    private String status;

    /** 发送时间 */
    private LocalDateTime sendTime;

    /** 创建人 id（新增时以登录人为准） */
    private Long creatorId;

    /** 创建人姓名 */
    private String creatorName;

    /** 归属部门 */
    private Long deptId;

    /** 备注 */
    private String remark;
}
