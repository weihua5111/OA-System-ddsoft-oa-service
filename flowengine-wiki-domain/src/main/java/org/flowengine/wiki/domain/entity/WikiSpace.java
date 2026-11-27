package org.flowengine.wiki.domain.entity;

import lombok.Data;
import org.flowengine.common.core.exception.ServiceException;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 企业百科空间（知识库）聚合根。
 * 20261127-chenweihua：纯 POJO（禁 MyBatis 注解），字段与 fe_wiki_space 迁移列一一对应。
 * 停用的空间对普通成员不可见，但文章保留、作者/管理员仍可从「我的文档」进入。
 */
@Data
public class WikiSpace implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private String name;

    private String description;

    /** 图标（前端图标名，空串表示用默认图标） */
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

    /** 启用状态 char(1)：0 正常 / 1 停用（与迁移默认值一致） */
    public static final String STATUS_ENABLED = "0";

    public boolean isEnabled() {
        return STATUS_ENABLED.equals(status);
    }

    /** 停用空间禁止再写入新文档：否则会出现「内容进了看不见的空间」 */
    public void assertWritable() {
        if (!isEnabled()) {
            throw new ServiceException("知识库已停用，无法写入文档");
        }
    }
}
