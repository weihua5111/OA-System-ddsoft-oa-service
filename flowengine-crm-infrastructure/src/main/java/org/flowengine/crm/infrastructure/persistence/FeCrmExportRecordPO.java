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
 * CRM 导出记录持久化对象（fe_crm_export_record）。
 *
 * <p>规范 R1/R2：表映射注解只允许出现在基础设施侧，领域实体保持纯 JavaBean。
 *
 * <p><b>tenant_id 故意不在这里赋值</b>：多租户拦截器会在 INSERT 语句里缺少该列时自动补上当前租户。
 */
@Data
@Accessors(chain = true)
@TableName("fe_crm_export_record")
public class FeCrmExportRecordPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String module;

    private String fileName;

    private String fileUrl;

    private Integer totalCount;

    private String status;

    /**
     * 生成进度 0-100（processing 期间递增，success 为 100）。
     * 20261026-chenweihua：列由迁移 V20261026_08 追加。
     */
    private Integer progress;

    private String errorMsg;

    private Long creatorId;

    private String creatorName;

    private Long deptId;

    private LocalDateTime exportTime;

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
