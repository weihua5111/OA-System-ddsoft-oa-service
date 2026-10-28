package org.flowengine.crm.application.cmd;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 导出记录命令对象。
 * 20261026-chenweihua：只承载业务列，审计列（createBy/createTime/updateBy/updateTime/
 * delFlag/tenantId/version）由服务端维护，前端提交一律忽略。
 *
 * <p><b>条数不接受前端传值</b>：导出条数由导出任务回填，
 * 前端传什么落什么的话，导出记录里的条数与文件里的行数就对不上。
 */
@Data
public class ExportRecordCmd {

    /** 主键，修改时必填 */
    private Long id;

    /** 导出模块 */
    private String module;

    /** 导出文件名 */
    private String fileName;

    /** 文件地址 */
    private String fileUrl;

    /** 导出条数（服务端回填，忽略前端传值） */
    private Integer totalCount;

    /** 处理状态：processing / success / failed */
    private String status;

    /** 失败原因 */
    private String errorMsg;

    /** 导出人 id（新增时以登录人为准） */
    private Long creatorId;

    /** 导出人姓名 */
    private String creatorName;

    /** 归属部门 */
    private Long deptId;

    /** 导出时间 */
    private LocalDateTime exportTime;
}
