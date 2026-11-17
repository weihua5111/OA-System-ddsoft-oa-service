package org.flowengine.partner.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 20261116-chenweihua
 * 知识库条目持久化对象（fe_partner_knowledge，迁移 40）。
 * 雪花主键 + @Version 全局乐观锁；零 XML、零裸 SQL。
 * updated_at 是 date 列（demo 种子日期粒度），用 LocalDate 落库。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_knowledge")
public class FePartnerKnowledgePO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String code;

    private String title;

    private String category;

    private String summary;

    private LocalDate updatedAt;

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