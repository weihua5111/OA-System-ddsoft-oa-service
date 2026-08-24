package org.flowengine.workflow.application.workflow.vo;

import lombok.Data;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class CategoryVO {

    private Long id;
    private String categoryName;
    private String categoryCode;
    private String parentId;
    private Integer categoryType;
    private Integer sort;
    private String icon;
    private String color;
    private Integer status;
    private Long tenantId;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private Integer delFlag;
    private String remark;
    
    // For tree structure
    private List<CategoryVO> children;
}
