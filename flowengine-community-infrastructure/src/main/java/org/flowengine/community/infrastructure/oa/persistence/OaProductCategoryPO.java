package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.time.LocalDateTime;

/**
 * OA产品分类PO
 */
@Data
@TableName("fe_oa_product_category")
public class OaProductCategoryPO {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    @TableField("category_name")
    private String categoryName;

    @TableField("parent_id")
    private String parentId;

    @TableField("sort")
    private Integer sort;

    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
}
