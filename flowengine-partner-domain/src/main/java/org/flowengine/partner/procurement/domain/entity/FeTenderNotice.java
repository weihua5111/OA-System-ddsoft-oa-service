package org.flowengine.partner.procurement.domain.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.partner.domain.common.JsonTextSerializer;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 招标公告（契约 06 卷 §6.5，表 fe_tender_notice，附录 A.100.25 TenderNotice）。
 * 20261117-chenweihua：status draft/published/archived；scope public/invited。
 * 对外只返回 published 且 scope 允许公开（服务层裁剪）。publishAt/registerDeadline 带小时；publicityUntil 日期。
 * attachments {name,size}[] 落 text 列。附录未列 version。
 */
@Data
@Accessors(chain = true)
public class FeTenderNotice implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long projectId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long lotId;

    /** 公告类型 11 类 */
    private String type;

    private String title;

    private String body;

    /** 发布时间 yyyy-MM-dd HH:mm:ss */
    private String publishAt;

    /** 公示截止 yyyy-MM-dd（结果类公告） */
    private String publicityUntil;

    /** 报名截止 yyyy-MM-dd HH:mm:ss（无标段公告自带） */
    private String registerDeadline;

    private String status;

    private String scope;

    /** 附件 {name,size}[] JSON */
    @JsonSerialize(using = JsonTextSerializer.class)
    private String attachments;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long relatedNoticeId;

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