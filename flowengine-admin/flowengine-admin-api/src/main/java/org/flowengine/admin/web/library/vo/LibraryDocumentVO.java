package org.flowengine.admin.web.library.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.flowengine.admin.domain.model.library.entity.LibraryDocumentPO;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 知识库文档VO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "知识库文档VO")
public class LibraryDocumentVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "文档ID")
    private Long id;

    @Schema(description = "知识库ID")
    private Long libraryId;

    @Schema(description = "知识库名称")
    private String libraryName;

    @Schema(description = "父文档ID")
    private Long parentId;

    @Schema(description = "文档标题")
    private String title;

    @Schema(description = "文档内容")
    private String content;

    @Schema(description = "文档摘要")
    private String summary;

    @Schema(description = "封面图片")
    private String coverImage;

    @Schema(description = "文档类型")
    private String documentType;

    @Schema(description = "外部链接URL")
    private String externalUrl;

    @Schema(description = "排序")
    private Integer sort;

    @Schema(description = "浏览次数")
    private Long viewCount;

    @Schema(description = "点赞次数")
    private Long likeCount;

    @Schema(description = "状态")
    private String status;

    @Schema(description = "是否置顶")
    private String isTop;

    @Schema(description = "是否推荐")
    private String isRecommend;

    @Schema(description = "SEO标题")
    private String seoTitle;

    @Schema(description = "SEO关键词")
    private String seoKeywords;

    @Schema(description = "SEO描述")
    private String seoDescription;

    @Schema(description = "备注")
    private String remark;

    @Schema(description = "创建者")
    private String createBy;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新者")
    private String updateBy;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;

    /**
     * 从实体转换
     */
    public static LibraryDocumentVO fromPO(LibraryDocumentPO po) {
        if (po == null) {
            return null;
        }
        LibraryDocumentVO vo = new LibraryDocumentVO();
        vo.setId(po.getId());
        vo.setLibraryId(po.getLibraryId());
        vo.setParentId(po.getParentId());
        vo.setTitle(po.getTitle());
        vo.setContent(po.getContent());
        vo.setSummary(po.getSummary());
        vo.setCoverImage(po.getCoverImage());
        vo.setDocumentType(po.getDocumentType());
        vo.setExternalUrl(po.getExternalUrl());
        vo.setSort(po.getSort());
        vo.setViewCount(po.getViewCount());
        vo.setLikeCount(po.getLikeCount());
        vo.setStatus(po.getStatus());
        vo.setIsTop(po.getIsTop());
        vo.setIsRecommend(po.getIsRecommend());
        vo.setSeoTitle(po.getSeoTitle());
        vo.setSeoKeywords(po.getSeoKeywords());
        vo.setSeoDescription(po.getSeoDescription());
        vo.setRemark(po.getRemark());
        vo.setCreateBy(po.getCreateBy());
        vo.setCreateTime(po.getCreateTime());
        vo.setUpdateBy(po.getUpdateBy());
        vo.setUpdateTime(po.getUpdateTime());
        return vo;
    }
}
