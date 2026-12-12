package org.flowengine.crm.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.common.mybatis.handler.JsonbTypeHandler;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * CRM 商机持久化对象（fe_crm_opportunity）。
 *
 * <p>规范 R1/R2：表映射注解只允许出现在 infrastructure 侧，领域实体保持纯 POJO。
 *
 * <p><b>jsonb 列必须逐个标注 {@code @TableField(typeHandler = JsonbTypeHandler.class)}</b>：
 * MyBatis 默认用 setString 绑定参数，而 PostgreSQL 的 jsonb 列不接受 character varying 参数，
 * 实测直接报「列的类型为 jsonb，但表达式的类型为 character varying」。
 * 该 handler 以 setObject(i, v, Types.OTHER) 绑定，PG 收到 unknown 才会隐式转 jsonb。
 *
 * <p><b>tenant_id 故意不在这里赋值</b>：多租户拦截器会在 INSERT 语句里缺少该列时自动补上当前租户；
 * 若实体自带 tenant_id，拦截器会跳过（避免同一列被指定两次），
 * 那就得由应用层保证写进去的租户号与当前租户一致 —— 与其两处维护，不如交给拦截器。
 */
@Data
@Accessors(chain = true)
@TableName(value = "fe_crm_opportunity", autoResultMap = true)
public class FeCrmOpportunityPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String oppNo;

    private String oppName;

    private Long customerId;

    private String customerName;

    private Long contactId;

    private String contactName;

    private BigDecimal amount;

    private String stage;

    private Integer probability;

    private String status;

    @TableField(value = "products", typeHandler = JsonbTypeHandler.class)
    private String products;

    private LocalDate expectedCloseDate;

    private LocalDate actualCloseDate;

    private String lossReason;

    /** 商机来源：visit / phone / online / referral / exhibition / other（BP-09） */
    private String source;

    /** 商机分类：new_customer / old_customer / channel / inquiry（BP-09） */
    private String category;

    /** 商机类型：product / service / renew（BP-09） */
    private String oppType;

    /** 最后跟进时间（BP-09） */
    private LocalDateTime lastFollowupTime;

    /** 下次跟进时间（BP-09） */
    private LocalDateTime nextFollowupTime;

    private Long ownerId;

    private String ownerName;

    private Long deptId;

    @TableField(value = "team", typeHandler = JsonbTypeHandler.class)
    private String team;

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
    /** 1 置顶（BP-14：置顶的记录在列表里排最前） */
    private String isTop;

}
