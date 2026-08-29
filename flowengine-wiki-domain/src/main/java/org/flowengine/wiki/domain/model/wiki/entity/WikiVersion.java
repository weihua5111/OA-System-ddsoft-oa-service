package org.flowengine.wiki.domain.model.wiki.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.domain.BaseEntity;

import java.time.LocalDateTime;

/**
 * 词条版本历史实体
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class WikiVersion extends BaseEntity {

    private static final long serialVersionUID = 1L;

    public WikiVersion() {
    }

    public WikiVersion(Long id) {
        this.setId(id);
    }

    /** 主键ID */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 词条ID */
    private Long articleId;

    /** 版本号 */
    private Integer version;

    /** 修改内容 */
    private String changeContent;

    /** 修改前的词条内容 */
    private String beforeContent;

    /** 修改后的词条内容 */
    private String afterContent;

    /** 修改人ID */
    private Long userId;

    /** 修改人名称 */
    private String userName;

    /** 创建时间 */
    private LocalDateTime createTime;
}
