package org.flowengine.wiki.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * 20261127-chenweihua
 * 百科空间持久化对象（fe_wiki_space）——字段与 V20261127_11 迁移列一一对应。
 * 表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持纯 POJO。
 */
@Data
@Accessors(chain = true)
@TableName("fe_wiki_space")
public class WikiSpacePO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String name;

    private String description;

    private String icon;

    private Integer sort;

    /** 0 正常 / 1 停用 */
    private String status;

    private String tenantId;

    private String delFlag;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;
}
