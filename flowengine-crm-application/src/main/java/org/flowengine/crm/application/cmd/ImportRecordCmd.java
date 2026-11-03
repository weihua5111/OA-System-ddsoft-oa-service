package org.flowengine.crm.application.cmd;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 导入记录命令对象。
 * 20261026-chenweihua：只承载业务列，审计列（createBy/createTime/updateBy/updateTime/
 * delFlag/tenantId/version）由服务端维护，前端提交一律忽略。
 *
 * <p><b>计数字段不接受前端传值</b>：总数、成功数、失败数由导入任务回填，
 * 前端传什么落什么的话，导入成功率就成了手工填的数字。
 */
@Data
public class ImportRecordCmd {

    /** 主键，修改时必填 */
    private Long id;

    /** 导入模块 */
    private String module;

    /** 导入文件名 */
    private String fileName;

    /** 总条数（服务端回填，忽略前端传值） */
    private Integer totalCount;

    /** 成功条数（服务端回填，忽略前端传值） */
    private Integer successCount;

    /** 失败条数（服务端回填，忽略前端传值） */
    private Integer failCount;

    /** 处理状态：processing / success / failed */
    private String status;

    /** 失败原因 */
    private String errorMsg;

    /**
     * 导入模板键（BP-06）。
     * 与 module 分开：module 是「导进哪个业务域」，templateKey 是「按哪张模板解析」。
     */
    private String templateKey;

    /**
     * 解析后的行数据（BP-06，JSON 文本）。
     * 预览与入库共用这一份，避免两边解析口径不一致。
     */
    private String previewPayload;

    /**
     * 逐行错误（BP-06，JSON 文本）：[{row, field, message}]。
     */
    private String errorDetail;

    /** 导入人 id（新增时以登录人为准） */
    private Long creatorId;

    /** 导入人姓名 */
    private String creatorName;

    /** 归属部门 */
    private Long deptId;

    /** 导入时间 */
    private LocalDateTime importTime;
}
