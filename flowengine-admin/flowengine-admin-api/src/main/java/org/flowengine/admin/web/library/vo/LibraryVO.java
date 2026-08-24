package org.flowengine.admin.web.library.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.flowengine.admin.domain.model.library.entity.LibraryPO;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 知识库VO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "知识库VO")
public class LibraryVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "知识库ID")
    private Long id;

    @Schema(description = "知识库名称")
    private String libraryName;

    @Schema(description = "知识库编码")
    private String libraryCode;

    @Schema(description = "知识库描述")
    private String description;

    @Schema(description = "封面图片")
    private String coverImage;

    @Schema(description = "分类")
    private String category;

    @Schema(description = "标签列表")
    private List<String> tagList;

    @Schema(description = "知识库简介")
    private String summary;

    @Schema(description = "允许外链")
    private String allowExternal;

    @Schema(description = "浏览次数")
    private Long viewCount;

    @Schema(description = "点赞次数")
    private Long likeCount;

    @Schema(description = "收藏次数")
    private Long collectCount;

    @Schema(description = "文档数量")
    private Integer documentCount;

    @Schema(description = "状态")
    private String status;

    @Schema(description = "发布状态")
    private Integer publishStatus;

    @Schema(description = "访问权限")
    private String accessLevel;

    @Schema(description = "发布时间")
    private LocalDateTime publishTime;

    @Schema(description = "下架时间")
    private LocalDateTime offlineTime;

    @Schema(description = "排序")
    private Integer sort;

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
    public static LibraryVO fromPO(LibraryPO po) {
        if (po == null) {
            return null;
        }
        LibraryVO vo = new LibraryVO();
        vo.setId(po.getId());
        vo.setLibraryName(po.getLibraryName());
        vo.setLibraryCode(po.getLibraryCode());
        vo.setDescription(po.getDescription());
        vo.setCoverImage(po.getCoverImage());
        vo.setCategory(po.getCategory());
        vo.setSummary(po.getSummary());
        vo.setAllowExternal(po.getAllowExternal());
        vo.setViewCount(po.getViewCount());
        vo.setLikeCount(po.getLikeCount());
        vo.setCollectCount(po.getCollectCount());
        vo.setDocumentCount(po.getDocumentCount());
        vo.setStatus(po.getStatus());
        vo.setPublishStatus(po.getPublishStatus());
        vo.setAccessLevel(po.getAccessLevel());
        vo.setPublishTime(po.getPublishTime());
        vo.setOfflineTime(po.getOfflineTime());
        vo.setSort(po.getSort());
        vo.setRemark(po.getRemark());
        vo.setCreateBy(po.getCreateBy());
        vo.setCreateTime(po.getCreateTime());
        vo.setUpdateBy(po.getUpdateBy());
        vo.setUpdateTime(po.getUpdateTime());

        if (po.getTags() != null && !po.getTags().isEmpty()) {
            vo.setTagList(List.of(po.getTags().split(",")));
        }
        return vo;
    }
}
