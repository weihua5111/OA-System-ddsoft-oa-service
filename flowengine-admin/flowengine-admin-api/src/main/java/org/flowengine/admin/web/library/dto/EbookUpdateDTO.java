package org.flowengine.admin.web.library.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 电子书更新DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "电子书更新DTO")
public class EbookUpdateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "电子书ID")
    @NotNull(message = "电子书ID不能为空")
    private Long id;

    @Schema(description = "电子书名称")
    @Size(max = 100, message = "电子书名称长度不能超过100个字符")
    private String ebookName;

    @Schema(description = "作者")
    @Size(max = 50, message = "作者长度不能超过50个字符")
    private String author;

    @Schema(description = "译者")
    @Size(max = 50, message = "译者长度不能超过50个字符")
    private String translator;

    @Schema(description = "出版社")
    @Size(max = 100, message = "出版社长度不能超过100个字符")
    private String publisher;

    @Schema(description = "出版日期")
    private LocalDateTime publishDate;

    @Schema(description = "电子书描述")
    @Size(max = 1000, message = "描述长度不能超过1000个字符")
    private String description;

    @Schema(description = "封面图片")
    private String coverImage;

    @Schema(description = "分类")
    @Size(max = 50, message = "分类长度不能超过50个字符")
    private String category;

    @Schema(description = "标签列表")
    private List<String> tags;

    @Schema(description = "电子书简介")
    @Size(max = 2000, message = "简介长度不能超过2000个字符")
    private String summary;

    @Schema(description = "ISBN号")
    @Size(max = 20, message = "ISBN长度不能超过20个字符")
    private String isbn;

    @Schema(description = "电子书格式：epub、pdf、mobi")
    private String format;

    @Schema(description = "文件大小（字节）")
    private Long fileSize;

    @Schema(description = "文件路径")
    private String filePath;

    @Schema(description = "价格")
    private BigDecimal price;

    @Schema(description = "原价")
    private BigDecimal originalPrice;

    @Schema(description = "访问权限：public-公开，private-私有，会员-vip")
    private String accessLevel;

    @Schema(description = "排序")
    private Integer sort;

    @Schema(description = "备注")
    private String remark;
}
