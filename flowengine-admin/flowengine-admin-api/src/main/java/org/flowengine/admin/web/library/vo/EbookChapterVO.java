package org.flowengine.admin.web.library.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.flowengine.admin.domain.model.library.entity.EbookChapterPO;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 电子书章节VO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "电子书章节VO")
public class EbookChapterVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "章节ID")
    private Long id;

    @Schema(description = "电子书ID")
    private Long ebookId;

    @Schema(description = "电子书名称")
    private String ebookName;

    @Schema(description = "父章节ID")
    private Long parentId;

    @Schema(description = "章节标题")
    private String chapterTitle;

    @Schema(description = "章节编号")
    private Integer chapterNo;

    @Schema(description = "章节内容")
    private String content;

    @Schema(description = "章节摘要")
    private String summary;

    @Schema(description = "章节类型")
    private String chapterType;

    @Schema(description = "是否免费试读")
    private Integer isFreeRead;

    @Schema(description = "排序")
    private Integer sort;

    @Schema(description = "阅读次数")
    private Long viewCount;

    @Schema(description = "字数")
    private Integer wordCount;

    @Schema(description = "状态")
    private String status;

    @Schema(description = "是否VIP章节")
    private Integer isVipChapter;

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

    @Schema(description = "子章节")
    private List<EbookChapterVO> children = new ArrayList<>();

    /**
     * 从实体转换
     */
    public static EbookChapterVO fromPO(EbookChapterPO po) {
        if (po == null) {
            return null;
        }
        EbookChapterVO vo = new EbookChapterVO();
        vo.setId(po.getId());
        vo.setEbookId(po.getEbookId());
        vo.setParentId(po.getParentId());
        vo.setChapterTitle(po.getChapterTitle());
        vo.setChapterNo(po.getChapterNo());
        vo.setContent(po.getContent());
        vo.setSummary(po.getSummary());
        vo.setChapterType(po.getChapterType());
        vo.setIsFreeRead(po.getIsFreeRead());
        vo.setSort(po.getSort());
        vo.setViewCount(po.getViewCount());
        vo.setWordCount(po.getWordCount());
        vo.setStatus(po.getStatus());
        vo.setIsVipChapter(po.getIsVipChapter());
        vo.setRemark(po.getRemark());
        vo.setCreateBy(po.getCreateBy());
        vo.setCreateTime(po.getCreateTime());
        vo.setUpdateBy(po.getUpdateBy());
        vo.setUpdateTime(po.getUpdateTime());
        return vo;
    }
}
