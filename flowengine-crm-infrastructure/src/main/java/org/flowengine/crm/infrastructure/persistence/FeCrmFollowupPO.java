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
 * CRM 跟进记录持久化对象（fe_crm_followup）。
 * 规范 §1.1：表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持纯 POJO。
 *
 * <p>attachments 是 jsonb 列，用 JsonbTypeHandler 保住「JSON 文本原样落库」的语义，
 * 用 JacksonTypeHandler 会把文本再包一层引号，库里存的就不是数组了。
 */
@Data
@Accessors(chain = true)
@TableName(value = "fe_crm_followup", autoResultMap = true)
public class FeCrmFollowupPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String bizType;

    private Long bizId;

    private String bizName;

    private String followType;

    private String content;

    private LocalDateTime followTime;

    private LocalDateTime nextFollowupTime;

    private String nextContent;

    /** 附件列表 JSON 文本 [{id, name, url}] */
    @TableField(typeHandler = JsonbTypeHandler.class)
    private String attachments;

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
