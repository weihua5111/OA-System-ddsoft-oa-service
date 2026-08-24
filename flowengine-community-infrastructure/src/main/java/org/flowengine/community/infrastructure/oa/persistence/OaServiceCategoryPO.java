package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.time.LocalDateTime;

/**
 * OA服务分类PO
 */
@Data
@TableName("fe_oa_service_category")
public class OaServiceCategoryPO {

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

    @TableField("status")
    private String status;

    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;

    // 别名字段，供 Controller 使用
    @TableField(exist = false)
    private String name;

    @TableField(exist = false)
    private String code;

    @TableField(exist = false)
    private Integer level;

    @TableField(exist = false)
    private String icon;

    @TableField(exist = false)
    private String color;

    @TableField(exist = false)
    private String memo;

    public String getName() { return name != null ? name : categoryName; }
    public void setName(String name) { this.name = name; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public Integer getLevel() { return level != null ? level : sort; }
    public void setLevel(Integer level) { this.level = level; }
    public String getIcon() { return icon; }
    public void setIcon(String icon) { this.icon = icon; }
    public String getColor() { return color; }
    public void setColor(String color) { this.color = color; }
    public String getMemo() { return memo; }
    public void setMemo(String memo) { this.memo = memo; }
}
