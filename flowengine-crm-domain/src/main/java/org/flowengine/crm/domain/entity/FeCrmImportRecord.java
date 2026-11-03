package org.flowengine.crm.domain.entity;

import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.crm.domain.common.JsonbTextSerializer;
import org.flowengine.crm.domain.support.CrmNumberSerializer;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * CRM 导入记录。
 * 20261026-chenweihua：导入是一次「把一批外部数据塞进系统」的动作，
 * 成功多少条、失败多少条、失败原因是什么都要留痕 ——
 * 数据没导进去时没有这份记录，用户看到的是「导入了但什么都没发生」，
 * 连是哪一行被拒绝都不知道。
 *
 * <p><b>计数不由前端决定</b>：成功数与失败数由导入任务回填，前端传什么落什么的话，
 * 导入成功率就成了手工填的数字。
 *
 * <p>本实体是纯 JavaBean，不带任何表映射注解（领域层红线 R1/R3）。
 */
@Data
@Accessors(chain = true)
public class FeCrmImportRecord implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 雪花主键，JSON 侧按字符串输出，避免 JS number 丢精度后按 id 查不到记录 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 导入模块（客户 / 线索 / 联系人等） */
    private String module;

    /** 导入文件名 */
    private String fileName;

    /** 总条数 */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer totalCount;

    /** 成功条数：由导入任务回填，不采信前端传值 */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer successCount;

    /** 失败条数：由导入任务回填，不采信前端传值 */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer failCount;

    /** 处理状态：processing / success / failed，见 RecordProcessStatusEnum */
    private String status;

    /** 失败原因 */
    private String errorMsg;

    /**
     * 导入模板键（BP-06）。
     * 20261102-chenweihua：与 module 分开 —— module 是「导进哪个业务域」，
     * templateKey 是「按哪张模板解析」。今天两者同值，
     * 但同一业务域支持两套模板时（简版 / 完整版）必须能分开。
     */
    private String templateKey;

    /**
     * 解析后的行数据（BP-06，JSON 文本）。
     * 预览与入库共用这一份 —— 解析两次就有两次口径，
     * 会出现「预览说没问题、入库却少一行」。
     */
    @JsonSerialize(using = JsonbTextSerializer.class)
    private String previewPayload;

    /**
     * 逐行错误（BP-06，JSON 文本）：[{row, field, message}]。
     * errorMsg 留给文件级失败（格式不支持 / 超条数上限 / 模板不匹配）。
     */
    @JsonSerialize(using = JsonbTextSerializer.class)
    private String errorDetail;

    /** 导入人 id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long creatorId;

    /** 导入人姓名 */
    private String creatorName;

    /** 归属部门 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    /** 导入时间 */
    private LocalDateTime importTime;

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
