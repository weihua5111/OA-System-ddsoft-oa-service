package org.flowengine.wiki.domain.entity;

import lombok.Data;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.wiki.domain.enums.WikiArticleStatus;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 企业百科文档聚合根。
 * 20261127-chenweihua：纯 POJO，字段与 fe_wiki_article 迁移列一一对应。
 * tags 为 JSON 数组字符串（text 列原样存取），领域层不解析——解析在应用层组装 VO 时做。
 *
 * <p>权限与状态守卫全部收敛在本类：作者本人或管理员可编辑；
 * 草稿/归档仅作者与管理员可读；归档为只读终态（要改先发布回 published）。
 */
@Data
public class WikiArticle implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long spaceId;

    private Long categoryId;

    private String title;

    /** 摘要（列表卡片展示，空串表示由正文自动截取） */
    private String summary;

    /** 富文本 HTML 原文（入站已清洗） */
    private String content;

    /** 去标签纯文本，供 ILIKE / pg_trgm 检索 */
    private String contentText;

    /** 标签 JSON 数组字符串 */
    private String tags;

    /** draft/published/archived，见 {@link WikiArticleStatus} */
    private String status;

    /** 置顶 char(1)：0 否 / 1 是 */
    private String topFlag;

    /** 精华 char(1)：0 否 / 1 是 */
    private String essenceFlag;

    /** 内容版本号，每次发布/线上编辑 +1 */
    private Integer version;

    private Integer readCount;

    private Integer likeCount;

    private Integer favoriteCount;

    private Long authorId;

    private LocalDateTime publishTime;

    private String tenantId;

    private String delFlag;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;

    /** 编辑/删除权：管理员放行，否则必须是作者本人 */
    public void assertEditableBy(Long userId, boolean isAdmin) {
        if (isAdmin) {
            return;
        }
        if (authorId == null || !authorId.equals(userId)) {
            throw new ServiceException("仅作者可操作该文档");
        }
    }

    /**
     * 阅读权：已发布对全员开放；草稿与归档只对作者/管理员开放。
     * 错误文案统一为「不存在」——避免通过提示差异探测他人未发布的内容。
     */
    public void assertReadableBy(Long userId, boolean isAdmin) {
        if (isAdmin || published()) {
            return;
        }
        if (authorId != null && authorId.equals(userId)) {
            return;
        }
        throw new ServiceException("文档不存在或未发布");
    }

    public boolean published() {
        return WikiArticleStatus.PUBLISHED.getCode().equals(status);
    }

    public boolean archived() {
        return WikiArticleStatus.ARCHIVED.getCode().equals(status);
    }

    /** 发布：草稿/归档 → 已发布，首次发布写入发布时间 */
    public void publish(LocalDateTime now) {
        this.status = WikiArticleStatus.PUBLISHED.getCode();
        if (this.publishTime == null) {
            this.publishTime = now;
        }
    }

    /** 归档：只读，不再出现在空间默认列表；归档前必须已是发布态 */
    public void archive() {
        if (!published()) {
            throw new ServiceException("仅已发布文档可归档");
        }
        this.status = WikiArticleStatus.ARCHIVED.getCode();
    }
}
