package org.flowengine.market.admin.domain.bo;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.page.PageQuery;

/**
 * 营销文章 BO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class MarketArticleBo extends PageQuery {

    /** 主键ID */
    private String id;

    /** 标题 */
    @NotBlank(message = "标题不能为空")
    private String title;

    /** 内容 */
    private String content;

    /** 封面图 */
    private String coverImage;

    /** 作者ID */
    private Long authorId;

    /** 作者名称 */
    private String authorName;

    /** 文章类型: 1-论坛帖子 2-课程 3-通知 */
    @NotBlank(message = "文章类型不能为空")
    private String articleType;

    /** 模块ID */
    private String moduleId;

    /** 栏目ID */
    private String columnId;

    /** 分类ID */
    private String classId;

    /** 标签(逗号分隔) */
    private String tags;

    /** 是否置顶: 0-否 1-是 */
    private Integer isTop;

    /** 是否加精: 0-否 1-是 */
    private Integer isFine;

    /** 状态: 0-草稿 1-已发布 */
    private Integer status;
}
