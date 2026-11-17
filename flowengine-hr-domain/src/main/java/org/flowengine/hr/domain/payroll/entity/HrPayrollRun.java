package org.flowengine.hr.domain.payroll.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.hr.domain.common.JsonBlockDeserializer;
import org.flowengine.hr.domain.common.JsonBlockSerializer;
import tools.jackson.databind.annotation.JsonDeserialize;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 薪酬核算单（表 hr_payroll_run，V20261117_08）。
 * 20261117-chenweihua：期间×部门范围；FR-PAY-06 同期间同范围唯一有效核算单由应用层幂等校验
 * （scope 为 JSON 列不建唯一索引）；状态机 draft/calculated/approved（预留）/paid/archived；
 * 契约 createBy/createTime 落公共列（实体公共列照 B1 加 @JsonIgnore，出参由应用层组装）；
 * voucher 为 FR-PAY-08 发放凭证附件 JSON（冻结 DTO 不含，出参契约不扩字段）。
 *
 * <p>实体直映（@TableName/@TableId ASSIGN_ID，照模块脚手架口径）；
 * id 雪花 Long + ToStringSerializer 字符串出参；JSON 整块 text 列用 String；
 * date 列 LocalDate、timestamp 列 LocalDateTime、numeric 列 BigDecimal、boolean 列 Boolean。
 */
@Data
@Accessors(chain = true)
@TableName("hr_payroll_run")
public class HrPayrollRun implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（雪花 ID，应用层生成，序列化为字符串避免前端精度丢失） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 核算月份 yyyy-MM（契约 month，非保留字照 B0 先例保留原名） */
    private String month;

    /** 核算范围 sys_dept.dept_id 数组 JSON 文本（契约 scopeDeptIds），整块读写 */
    @JsonSerialize(using = JsonBlockSerializer.class)
    @JsonDeserialize(using = JsonBlockDeserializer.class)
    private String scopeDeptIds;

    /** 状态机（契约 HrPayrollRunStatus 逐字）：draft 草稿 / calculated 已核算 / approved 已审批（预留）/ paid 已发放 / archived 已归档 */
    private String status;

    /** 审批流程实例 id（契约 processInstanceId；审批预留，对接 Flowable 前恒空，DTO 空串与 null 应用层互映射） */
    private String processInstanceId;

    /** 发放时刻 yyyy-MM-dd HH:mm:ss（契约 paidTime；未发放 DTO 为空串，落 null 应用层互映射） */
    private LocalDateTime paidTime;

    /** 发放凭证附件 JSON 文本 [{name, url}]（FR-PAY-08 发放登记凭证附件，后端字段；冻结 DTO 不含，出参契约不扩字段） */
    @JsonSerialize(using = JsonBlockSerializer.class)
    @JsonDeserialize(using = JsonBlockDeserializer.class)
    private String voucher;

    /** 备注 */
    private String remark;

    /** 逻辑删除标志（0 存在 1 删除；显式 UPDATE，不用 @TableLogic） */
    @JsonIgnore
    private String delFlag;

    /** 租户 id */
    @JsonIgnore
    private String tenantId;

    /** 乐观锁版本号：修改必带，仓储显式 WHERE revision 且 SET revision+1（不用 @Version） */
    private Integer revision;

    @JsonIgnore
    private String createBy;

    @JsonIgnore
    private LocalDateTime createTime;

    @JsonIgnore
    private String updateBy;

    @JsonIgnore
    private LocalDateTime updateTime;
}
