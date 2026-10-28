package org.flowengine.crm.domain.entity;

import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.crm.domain.support.CrmNumberSerializer;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * CRM 导出记录。
 * 20261026-chenweihua：导出是一次「把系统里的数据取出来」的动作，
 * 导出到哪儿、导了多少条、失败没有都要留痕 ——
 * 文件是异步生成的，用户十分钟后回来找不到文件时，
 * 只有这条记录能告诉他「那次导出失败了，原因是 XXX」。
 *
 * <p><b>条数不由前端决定</b>：导出条数由导出任务回填，前端传什么落什么的话，
 * 导出记录里的条数与文件里的行数就对不上。
 *
 * <p>本实体是纯 JavaBean，不带任何表映射注解（领域层红线 R1/R3）。
 */
@Data
@Accessors(chain = true)
public class FeCrmExportRecord implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 雪花主键，JSON 侧按字符串输出，避免 JS number 丢精度后按 id 查不到记录 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 导出模块（客户 / 线索 / 订单等） */
    private String module;

    /** 导出文件名 */
    private String fileName;

    /** 文件地址 */
    private String fileUrl;

    /** 导出条数：由导出任务回填，不采信前端传值 */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer totalCount;

    /** 处理状态：processing / success / failed，见 RecordProcessStatusEnum */
    private String status;

    /**
     * 生成进度 0-100。
     * 20261026-chenweihua：导出是异步任务，前端只能靠这个数字画进度条 ——
     * 没有它前端只能假装 0% 或 100%，用户点完导出只能干等。
     * 列定义见迁移 V20261026_08（success 时恒为 100）。
     */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer progress;

    /** 失败原因 */
    private String errorMsg;

    /** 导出人 id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long creatorId;

    /** 导出人姓名 */
    private String creatorName;

    /** 归属部门 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    /** 导出时间 */
    private LocalDateTime exportTime;

    /** 逻辑删除标记：0 有效 / 1 已删除 */
    private String delFlag;

    /** 租户号 */
    private String tenantId;

    /** 版本号 */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer version;

    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}
