package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * OA专题分类PO
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_oa_special_classify")
@KeySequence("fe_oa_special_classify_seq")
public class OaSpecialClassifyPO extends OaBasePO {

    @TableField("classify_name")
    private String classifyName;

    @TableField("parent_id")
    private String parentId;

    @TableField("classify_id")
    private String classifyId;

    @TableField("sort")
    private Integer sort;

    @TableField("status")
    private String status;
}
