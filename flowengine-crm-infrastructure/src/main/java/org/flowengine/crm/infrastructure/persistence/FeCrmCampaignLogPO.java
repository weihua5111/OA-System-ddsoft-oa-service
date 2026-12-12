package org.flowengine.crm.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * CRM 营销活动日志持久化对象（fe_crm_campaign_log）。
 *
 * <p>规范 R1/R2：表映射注解只允许出现在基础设施侧，领域实体保持纯 JavaBean。
 *
 * <p><b>tenant_id 故意不在这里赋值</b>：多租户拦截器会在 INSERT 缺少该列时自动补当前租户，
 * 实体自带反而会被跳过，等于把「租户正确」的责任挪到应用层。
 */
@Data
@Accessors(chain = true)
@TableName(value = "fe_crm_campaign_log", autoResultMap = true)
public class FeCrmCampaignLogPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long campaignId;

    private String content;

    private Long creatorId;

    private String creatorName;

    private Long deptId;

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
