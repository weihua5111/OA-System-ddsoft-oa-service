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
 * 伙伴标签持久化对象（fe_partner_tag）。
 * 雪花主键 + @Version 全局乐观锁；零 XML、零裸 SQL。remark 列不在对外形状，不映射。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_tag")
public class FePartnerTagPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String name;

    private String color;

    private String delFlag;

    private String tenantId;

    @Version
    private Integer version;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;
}