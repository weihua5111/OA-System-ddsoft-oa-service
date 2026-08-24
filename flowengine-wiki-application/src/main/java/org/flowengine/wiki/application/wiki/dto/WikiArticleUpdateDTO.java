package org.flowengine.wiki.application.wiki.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 更新词条DTO
 */
@Data
public class WikiArticleUpdateDTO {

    /** 词条ID */
    @NotNull(message = "词条ID不能为空")
    private Long id;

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

    /** 修改说明 */
    @Size(max = 500, message = "修改说明不能超过500字符")
    private String changeContent;
}
