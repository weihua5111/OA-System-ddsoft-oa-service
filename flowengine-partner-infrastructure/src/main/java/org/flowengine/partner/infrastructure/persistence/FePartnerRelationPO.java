package org.flowengine.partner.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * 20261115-chenweihua
 * 伙伴间关系持久化对象（fe_partner_relation）。
 * 雪花主键 + @Version 全局乐观锁；零 XML、零裸 SQL。
 * 契约字段 desc 落库列 relation_desc（避开近保留字），Converter 映射；remark 列不在对外形状，不映射。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_relation")
public class FePartnerRelationPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long partnerId;

    private Long relatedPartnerId;

    private String relatedName;

    private String relationType;

    /** 契约字段 desc 的落库列名 */
    private String relationDesc;

    private String delFlag;

    private String tenantId;

    @Version
    private Integer version;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;
}