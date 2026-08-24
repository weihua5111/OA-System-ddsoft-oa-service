package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.time.LocalDateTime;

/**
 * OA表单模板PO
 */
@Data
@TableName("fe_oa_form_template")
public class OaFormTemplatePO {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    private String templateName;

    private String templateCode;

    private String categoryId;

    private String categoryName;

    private String templateType;

    private String description;

    private String content;

    private String coverUrl;

    private Integer useCount;

    private String isRecommend;

    private String isPublic;

    private String source;

    private String publishStatus;

    private Integer sort;

    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
    private String remark;
}
