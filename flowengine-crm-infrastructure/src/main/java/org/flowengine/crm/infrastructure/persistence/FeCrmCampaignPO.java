package org.flowengine.crm.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * CRM 营销活动持久化对象（fe_crm_campaign）。
 *
 * <p>规范 R1/R2：表映射注解只允许出现在基础设施侧，领域实体保持纯 JavaBean。
 *
 * <p><b>tenant_id 故意不在这里赋值</b>：多租户拦截器会在 INSERT 语句里缺少该列时自动补上当前租户；
 * 若实体自带 tenant_id，拦截器会跳过（避免同一列被指定两次），
 * 那就得由应用层保证写进去的租户号与当前租户一致 —— 与其两处维护，不如交给拦截器。
 */
@Data
@Accessors(chain = true)
@TableName(value = "fe_crm_campaign", autoResultMap = true)
public class FeCrmCampaignPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String campaignNo;

    private String campaignName;

    private String campaignType;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    private String status;

    private BigDecimal budget;

    private BigDecimal actualCost;

    private Integer targetCount;

    private Integer actualCount;

    private String content;

    private String summary;

    private String address;

    private BigDecimal expectedIncome;

    private BigDecimal actualIncome;

    private String participants;

    private Long summaryBy;

    private String summaryByName;

    private LocalDateTime summaryTime;

    private Long ownerId;

    private String ownerName;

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
