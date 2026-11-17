package org.flowengine.partner.domain.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 站内信（契约 05 卷 §5.9 专项族 notify，表 fe_partner_message，迁移 50）。
 * 20261116-chenweihua：种子 20 条 ms01–ms20（id 9201–9220），运行期只翻转已读态。
 *
 * <p>纯 POJO；对外字段以附录 A.100.18 为准
 * （id/category/level/title/content/partnerId?/bizNo?/route?/createdAt/read）。
 * 附录未列 version ⇒ 无 version 字段、PO 无 @Version、update 不做乐观锁。
 * createdAt 日期粒度 yyyy-MM-dd，String 承接，PO date 列；read 布尔。
 */
@Data
@Accessors(chain = true)
public class FePartnerMessage implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** message_category：system/approval/expiry/risk/performance/biz */
    private String category;

    /** message_level：normal/important/urgent */
    private String level;

    /** 标题 */
    private String title;

    /** 正文 */
    private String content;

    /** 关联伙伴主档 id（系统公告可空） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    /** 关联业务单号（可空） */
    private String bizNo;

    /** 前端跳转路由（可空） */
    private String route;

    /** 创建日期 yyyy-MM-dd */
    private String createdAt;

    /** 是否已读 */
    private Boolean read;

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