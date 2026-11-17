package org.flowengine.partner.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * 20261116-chenweihua
 * 门户课程目录持久化对象（fe_partner_portal_course，迁移 41）。
 * 雪花主键 + @Version 全局乐观锁；零 XML、零裸 SQL。只读 catalog（6 门课种子）。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_portal_course")
public class FePartnerPortalCoursePO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String code;

    private String title;

    private String category;

    private Integer hours;

    private Boolean required;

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
