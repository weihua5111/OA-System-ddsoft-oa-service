package org.flowengine.wiki.application.wiki.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 创建词条DTO
 */
@Data
public class WikiArticleCreateDTO {

    /** 词条标题 */
    @NotBlank(message = "词条标题不能为空")
    @Size(max = 100, message = "词条标题不能超过100字符")
    private String entryTitle;

    /** 词条内容 */
    @NotBlank(message = "词条内容不能为空")
    private String entryContent;

    /** 分类ID */
    private Long categoryId;

    /** 标签列表 */
    private List<String> tags;
}
