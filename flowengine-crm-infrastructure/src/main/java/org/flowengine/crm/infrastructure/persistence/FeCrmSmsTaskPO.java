package org.flowengine.crm.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.common.mybatis.handler.JsonbTypeHandler;

import java.time.LocalDateTime;

/**
 * 20261026-chenweihua
 * CRM 短信群发持久化对象（fe_crm_sms_task）。
 *
 * <p>规范 R1/R2：表映射注解只允许出现在基础设施侧，领域实体保持纯 JavaBean。
 *
 * <p><b>tenant_id 故意不在这里赋值</b>：多租户拦截器会在 INSERT 语句里缺少该列时自动补上当前租户；
 * 若实体自带 tenant_id，拦截器会跳过（避免同一列被指定两次），
 * 那就得由应用层保证写进去的租户号与当前租户一致 —— 与其两处维护，不如交给拦截器。
 *
 * <p><b>target_ids 是 jsonb 列</b>：库侧用 String 承接并挂 JsonbTypeHandler ——
 * MyBatis 默认按 character varying 绑参，PG 的 jsonb 列不接收 varchar 会直接报错。
 */
@Data
@Accessors(chain = true)
@TableName("fe_crm_sms_task")
public class FeCrmSmsTaskPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String taskNo;

    private String taskName;

    private String content;

    private String targetType;

    /** 目标名单 id 列表（jsonb，存 JSON 数组文本） */
    @TableField(typeHandler = JsonbTypeHandler.class)
    private String targetIds;

    private Integer targetCount;

    private String status;

    private Long auditUserId;

    private String auditUserName;

    private LocalDateTime auditTime;

    private String auditRemark;

    private LocalDateTime sendTime;

    private Integer sentCount;

    private Integer arriveCount;

    private Long creatorId;

    private String creatorName;

    private Long deptId;

    private String remark;

    private String delFlag;

    private String tenantId;

    private Integer version;

    private Long createBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    private Long updateBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
