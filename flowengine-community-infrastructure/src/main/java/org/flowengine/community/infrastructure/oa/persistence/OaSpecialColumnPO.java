package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * OA专题栏目PO
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_oa_special_column")
@KeySequence("fe_oa_special_column_seq")
public class OaSpecialColumnPO extends OaBasePO {

    @TableField("column_name")
    private String columnName;

    @TableField("column_code")
    private String columnCode;

    @TableField("classify_id")
    private String classifyId;

    @TableField("cover_url")
    private String coverUrl;

    @TableField("description")
    private String description;

    @TableField("sort")
    private Integer sort;

    @TableField("status")
    private String status;
}
