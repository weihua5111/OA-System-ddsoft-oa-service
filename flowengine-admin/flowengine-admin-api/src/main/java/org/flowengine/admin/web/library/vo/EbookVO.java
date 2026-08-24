package org.flowengine.admin.web.library.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.flowengine.admin.domain.model.library.entity.EbookPO;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 电子书VO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "电子书VO")
public class EbookVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "电子书ID")
    private Long id;

    @Schema(description = "电子书名称")
    private String ebookName;

    @Schema(description = "电子书编码")
    private String ebookCode;

    @Schema(description = "作者")
    private String author;

    @Schema(description = "译者")
    private String translator;

    @Schema(description = "出版社")
    private String publisher;

    @Schema(description = "出版日期")
    private LocalDateTime publishDate;

    @Schema(description = "电子书描述")
    private String description;

    @Schema(description = "封面图片")
    private String coverImage;

    @Schema(description = "分类")
    private String category;

    @Schema(description = "标签列表")
    private List<String> tagList;

    @Schema(description = "电子书简介")
    private String summary;

    @Schema(description = "ISBN号")
    private String isbn;

    @Schema(description = "电子书格式")
    private String format;

    @Schema(description = "文件大小")
    private Long fileSize;

    @Schema(description = "文件路径")
    private String filePath;

    @Schema(description = "价格")
    private BigDecimal price;

    @Schema(description = "原价")
    private BigDecimal originalPrice;

    @Schema(description = "浏览次数")
    private Long viewCount;

    @Schema(description = "阅读次数")
    private Long readCount;

    @Schema(description = "下载次数")
    private Long downloadCount;

    @Schema(description = "评分")
    private Double score;

    @Schema(description = "评分人数")
    private Integer scoreCount;

    @Schema(description = "章节数量")
    private Integer chapterCount;

    @Schema(description = "字数")
    private Long wordCount;

    @Schema(description = "状态")
    private String status;

    @Schema(description = "发布状态")
    private Integer publishStatus;

    @Schema(description = "是否免费")
    private Integer isFree;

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
    public static EbookVO fromPO(EbookPO po) {
        if (po == null) {
            return null;
        }
        EbookVO vo = new EbookVO();
        vo.setId(po.getId());
        vo.setEbookName(po.getEbookName());
        vo.setEbookCode(po.getEbookCode());
        vo.setAuthor(po.getAuthor());
        vo.setTranslator(po.getTranslator());
        vo.setPublisher(po.getPublisher());
        vo.setPublishDate(po.getPublishDate());
        vo.setDescription(po.getDescription());
        vo.setCoverImage(po.getCoverImage());
        vo.setCategory(po.getCategory());
        vo.setSummary(po.getSummary());
        vo.setIsbn(po.getIsbn());
        vo.setFormat(po.getFormat());
        vo.setFileSize(po.getFileSize());
        vo.setFilePath(po.getFilePath());
        vo.setPrice(po.getPrice());
        vo.setOriginalPrice(po.getOriginalPrice());
        vo.setViewCount(po.getViewCount());
        vo.setReadCount(po.getReadCount());
        vo.setDownloadCount(po.getDownloadCount());
        vo.setScore(po.getScore());
        vo.setScoreCount(po.getScoreCount());
        vo.setChapterCount(po.getChapterCount());
        vo.setWordCount(po.getWordCount());
        vo.setStatus(po.getStatus());
        vo.setPublishStatus(po.getPublishStatus());
        vo.setIsFree(po.getIsFree());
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
