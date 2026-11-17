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
 * 投诉建议（契约 06 卷 §6.8，表 fe_tender_feedback，附录 FeedbackRecord = FeedbackInput + id/at/status/reply）。
 * 20261117-chenweihua：kind FeedbackKind；status accepted/processing/replied；contact/projectCode 可空。
 * 标题 4–50 字、内容 10–500 字校验（服务层）；at 带小时 yyyy-MM-dd HH:mm:ss。
 */
@Data
@Accessors(chain = true)
public class FeTenderFeedback implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    private String kind;

    private String title;

    private String content;

    private String contact;

    private String projectCode;

    /** 提交时间 yyyy-MM-dd HH:mm:ss */
    private String at;

    private String status;

    private String reply;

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