package org.flowengine.partner.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 20261116-chenweihua
 * 站内信持久化对象（fe_partner_message，迁移 50）。
 * 雪花主键；附录 A.100.18 未列 version ⇒ 无 @Version，update 不做乐观锁。零 XML、零裸 SQL。
 * created_at 是 date 列（demo 日期粒度），用 LocalDate 落库；read 布尔列。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_message")
public class FePartnerMessagePO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String category;

    private String level;

    private String title;

    private String content;

    private Long partnerId;

    private String bizNo;

    private String route;

    private LocalDate createdAt;

    private Boolean read;

    private String remark;

    private String delFlag;

    private String tenantId;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;
}