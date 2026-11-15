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
 * 伙伴分类持久化对象（fe_partner_category）。
 * 契约 00 卷：表映射注解只在 infrastructure 侧 PO，领域实体保持纯 POJO。
 * 雪花主键 + @Version 全局乐观锁；条件查询全走 LambdaQueryWrapper，零 XML、零裸 SQL。
 * remark 列不在对外形状（附录 A.11），不映射，落库取默认值。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_category")
public class FePartnerCategoryPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long parentId;

    private String name;

    private String code;

    private String type;

    private Integer sort;

    private String delFlag;

    private String tenantId;

    @Version
    private Integer version;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;
}