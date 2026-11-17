package org.flowengine.partner.procurement.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 公告持久化对象（fe_tender_notice，迁移 58）。20261117-chenweihua：publish_at/register_deadline timestamp；
 * publicity_until date；attachments text JSON。附录未列 version。零 XML、零裸 SQL。
 */
@Data
@Accessors(chain = true)
@TableName("fe_tender_notice")
public class FeTenderNoticePO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long projectId;
    private Long lotId;
    private String type;
    private String title;
    private String body;
    private LocalDateTime publishAt;
    private LocalDate publicityUntil;
    private LocalDateTime registerDeadline;
    private String status;
    private String scope;
    private String attachments;
    private Long relatedNoticeId;
    private String remark;
    private String delFlag;
    private String tenantId;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
}