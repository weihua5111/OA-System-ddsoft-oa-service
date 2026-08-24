package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * OA服务详情PO
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_oa_service_detail")
@KeySequence("fe_oa_service_detail_seq")
public class OaServiceDetailPO extends OaBasePO {

    @TableField("service_id")
    private String serviceId;

    @TableField("detail_title")
    private String detailTitle;

    @TableField("detail_content")
    private String detailContent;

    @TableField("detail_type")
    private String detailType;

    @TableField("sort")
    private Integer sort;

    @TableField("status")
    private String status;

    // Controller 别名方法
    public String getTitle() { return detailTitle; }
    public void setTitle(String title) { this.detailTitle = title; }
    public String getContent() { return detailContent; }
    public void setContent(String content) { this.detailContent = content; }
}
