package org.flowengine.partner.procurement.domain.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 门户资讯（契约 06 卷 §6.8，表 fe_tender_news，附录 PortalNewsItem）。
 * 20261117-chenweihua：tag NewsTag（policy/platform/industry）；publishAt 日期粒度 yyyy-MM-dd，按倒序。
 */
@Data
@Accessors(chain = true)
public class FeTenderNews implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    private String title;

    private String tag;

    /** 发布日期 yyyy-MM-dd */
    private String publishAt;

    private String summary;

    @JsonIgnore
    private String remark;
    @JsonIgnore
    private String delFlag;
    @JsonIgnore
    private String tenantId;
    @JsonIgnore
    private String createBy;
    @JsonIgnore
    private LocalDateTime createTime;
    @JsonIgnore
    private String updateBy;
    @JsonIgnore
    private LocalDateTime updateTime;
}