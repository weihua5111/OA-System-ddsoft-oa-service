package org.flowengine.crm.application.cmd;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 邮件群发命令对象。
 * 20261026-chenweihua：只承载业务列，审计列（createBy/createTime/updateBy/updateTime/
 * delFlag/tenantId/version）由服务端维护，前端提交一律忽略。
 *
 * <p><b>计数字段不接受前端传值</b>：目标数、已发送数、到达数由服务端算与回填，
 * 前端传什么落什么的话，邮件到达率就成了手工填的数字。
 */
@Data
public class EmailTaskCmd {

    /** 主键，修改时必填 */
    private Long id;

    /** 任务编号，留空由服务端按雪花 id 生成 */
    private String taskNo;

    /** 任务名称 */
    private String taskName;

    /** 邮件正文 */
    private String content;

    /**
     * 引用的邮件模板 id（BP-07）。
     *
     * <p>20261102-chenweihua：原型《新建群发》有「从邮件模板库选择」入口，
     * 选完把模板内容填进正文；这里额外记下用的是哪个模板，
     * 事后才查得到「这单用的是哪个模板」。
     */
    private Long templateId;

    /** 目标类型：customer 按客户 / contact 按联系人 */
    private String targetType;

    /** 目标名单 id 列表 */
    private List<String> targetIds;

    /** 目标数量（服务端按名单长度算，忽略前端传值） */
    private Integer targetCount;

    /** 状态：仅新增时可传 未提交 / 待审核；修改时忽略，状态由审核动作推进 */
    private String status;

    /** 审核人 id（服务端维护，忽略前端传值） */
    private Long auditUserId;

    /** 审核人姓名（服务端维护，忽略前端传值） */
    private String auditUserName;

    /** 审核时间（服务端维护，忽略前端传值） */
    private LocalDateTime auditTime;

    /** 审核备注（服务端维护，忽略前端传值） */
    private String auditRemark;

    /** 发送时间（服务端维护，忽略前端传值） */
    private LocalDateTime sendTime;

    /** 已发送数（服务端回填，忽略前端传值） */
    private Integer sentCount;

    /** 到达数（服务端回填，忽略前端传值） */
    private Integer arriveCount;

    /** 创建人 id（新增时以登录人为准，忽略前端传值） */
    private Long creatorId;

    /** 创建人姓名（新增时以登录人为准，忽略前端传值） */
    private String creatorName;

    /** 归属部门 */
    private Long deptId;

    /** 备注 */
    private String remark;
}
