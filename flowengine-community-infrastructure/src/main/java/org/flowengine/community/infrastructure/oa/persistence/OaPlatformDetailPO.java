package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;

/**
 * OA平台详情PO
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_oa_platform_detail")
@KeySequence("fe_oa_platform_detail_seq")
public class OaPlatformDetailPO extends OaBasePO {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableField("platform_id")
    private String platformId;

    @TableField("detail_title")
    private String detailTitle;

    @TableField("detail_content")
    private String detailContent;

    @TableField("detail_type")
    private String detailType;

    @TableField("status")
    private String status;

    @TableField("sort")
    private Integer sort;

    // 别名方法，供 Controller 使用
    public String getTitle() { return detailTitle; }
    public void setTitle(String title) { this.detailTitle = title; }
    public String getContent() { return detailContent; }
    public void setContent(String content) { this.detailContent = content; }
}
