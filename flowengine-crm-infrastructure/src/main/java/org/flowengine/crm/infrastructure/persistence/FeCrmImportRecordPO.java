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
 * 20261026-chenweihua
 * CRM 导入记录持久化对象（fe_crm_import_record）。
 *
 * <p>规范 R1/R2：表映射注解只允许出现在基础设施侧，领域实体保持纯 JavaBean。
 *
 * <p><b>tenant_id 故意不在这里赋值</b>：多租户拦截器会在 INSERT 语句里缺少该列时自动补上当前租户。
 */
@Data
@Accessors(chain = true)
@TableName("fe_crm_import_record")
public class FeCrmImportRecordPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String module;

    private String fileName;

    private Integer totalCount;

    private Integer successCount;

    private Integer failCount;

    private String status;

    private String errorMsg;

    private Long creatorId;

    private String creatorName;

    private Long deptId;

    private LocalDateTime importTime;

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
