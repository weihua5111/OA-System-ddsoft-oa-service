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
 * CRM 导入记录持久化对象（fe_crm_import_record）。
 *
 * <p>规范 R1/R2：表映射注解只允许出现在基础设施侧，领域实体保持纯 JavaBean。
 *
 * <p><b>tenant_id 故意不在这里赋值</b>：多租户拦截器会在 INSERT 语句里缺少该列时自动补上当前租户。
 */
@Data
@Accessors(chain = true)
@TableName(value = "fe_crm_import_record", autoResultMap = true)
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

    /**
     * 导入模板键（BP-06）。
     * 与 module 同值时是冗余，但两者语义不同：module 是「导进哪个业务域」，
     * templateKey 是「按哪张模板解析」—— 将来同一业务域支持两套模板时（简版 / 完整版）
     * 就要分开。
     */
    private String templateKey;

    /**
     * 解析后的行数据（BP-06，jsonb）。
     * 预览与入库共用这一份，避免两边解析口径不一致。
     */
    @TableField(typeHandler = JsonbTypeHandler.class)
    private String previewPayload;

    /**
     * 逐行错误（BP-06，jsonb）：[{row, field, message}]。
     * errorMsg 留给文件级失败（格式不支持 / 超条数上限）。
     */
    @TableField(typeHandler = JsonbTypeHandler.class)
    private String errorDetail;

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
