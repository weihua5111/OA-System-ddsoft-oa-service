package org.flowengine.form.api.formdata.dto;

import lombok.Data;

/**
 * VO（管理员页面用）
 */
@Data
public class PhysicalTableInfoVO {
    private Long id;
    private String formKey;
    private Integer formVersion;
    private String tableName;
    private String tableComment;
    private Integer status;
    private Integer activated;
    private Long recordCount;
    private String createdBy;
    private String createdTime;
    private String updatedTime;
    /** 物理表实际是否存在（防止元数据脏） */
    private Boolean actuallyExists;
}