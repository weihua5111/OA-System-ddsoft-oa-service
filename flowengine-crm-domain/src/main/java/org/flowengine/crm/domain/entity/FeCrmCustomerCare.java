package org.flowengine.crm.domain.entity;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import org.flowengine.crm.domain.support.CrmNumberSerializer;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * CRM 客户关怀（生日/节日提醒）。
 * 20261026-chenweihua：一条关怀记录挂在客户与联系人身上，处理结果与处理人回填在同一行，
 * 不另建处理流水表 —— 关怀记录的生命周期就这一次提醒，处理一次即结束，没有多次留痕的必要。
 *
 * <p><b>已过期不落库</b>：过期是查询期按生日推算出来的状态，
 * 库里存的仍是未处理；这样不依赖定时任务扫库，任务漏跑也不会漏掉过期提醒。
 *
 * <p><b>本实体是纯 JavaBean</b>：不带任何表映射注解，表映射与持久化对象都放在基础设施侧。
 */
@Data
@Accessors(chain = true)
public class FeCrmCustomerCare implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 雪花主键，JSON 侧按字符串输出，避免 JS number 丢精度后按 id 查不到记录 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 客户 id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long customerId;

    /** 客户名称（冗余列，列表页直接读，不回查客户表） */
    private String customerName;

    /** 联系人 id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long contactId;

    /** 联系人姓名（冗余列） */
    private String contactName;

    /** 生日（存出生年月日，过期判定只取月与日） */
    private LocalDate birthday;

    /** 关怀类型：birthday 生日 / holiday 节假日 */
    private String careType;

    /** 处理状态：unhandled 未处理 / handled 已处理 / ignored 已忽略（expired 为查询期算出，不落库） */
    private String status;

    /** 处理时间 */
    private LocalDateTime handleTime;

    /** 处理人 id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long handleUserId;

    /** 处理人姓名（冗余列） */
    private String handleUserName;

    /** 祝福语内容 */
    private String wishContent;

    /** 发送渠道 */
    private String sendChannel;

    /** 备注 */
    private String remark;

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
