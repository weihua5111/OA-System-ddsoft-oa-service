package org.flowengine.wiki.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * 20261127-chenweihua
 * 百科目录持久化对象（fe_wiki_category）。parent_id=0 为一级目录。
 */
@Data
@Accessors(chain = true)
@TableName("fe_wiki_category")
public class WikiCategoryPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long spaceId;

    private Long parentId;

    private String name;

    private Integer sort;

    private String tenantId;

    private String delFlag;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;
}
