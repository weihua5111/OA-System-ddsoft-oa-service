package org.flowengine.partner.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 20261116-chenweihua
 * 伙伴 QBR 评审持久化对象（fe_partner_qbr_review，迁移 26）。
 * 雪花主键 + @Version 全局乐观锁；零 XML、零裸 SQL。
 *
 * <p><b>items 是 text 列</b>（契约 00 卷 §4：JSON 一律 text）——
 * 纯 String 承接，不挂任何 TypeHandler，QbrItem[] JSON 文本原样落库。
 * review_date 是 date 列，用 LocalDate 落库。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_qbr_review")
public class FePartnerQbrReviewPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long partnerId;

    private String period;

    private LocalDate reviewDate;

    private String attendees;

    private BigDecimal score;

    private String status;

    private String summary;

    /** 改进项 QbrItem[] JSON 文本 */
    private String items;

    private String remark;

    private String delFlag;

    private String tenantId;

    @Version
    private Integer version;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;
}
