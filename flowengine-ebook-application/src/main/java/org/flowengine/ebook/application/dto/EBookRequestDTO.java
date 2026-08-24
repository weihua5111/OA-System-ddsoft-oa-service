package org.flowengine.ebook.application.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 电子书请求DTO
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Data
public class EBookRequestDTO {

    private String id;

    @NotBlank(message = "书名不能为空")
    private String title;

    private String subTitle;

    private String coverPath;

    private String moduleId;

    @NotBlank(message = "栏目不能为空")
    private String columnId;

    @NotBlank(message = "分类不能为空")
    private String categoryId;

    private String description;

    private String url;

    private String publicFlag = "1";
}