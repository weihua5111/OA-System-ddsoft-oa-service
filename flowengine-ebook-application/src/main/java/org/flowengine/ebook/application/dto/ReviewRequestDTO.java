package org.flowengine.ebook.application.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 书评请求DTO
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Data
public class ReviewRequestDTO {

    private String id;

    @NotBlank(message = "电子书ID不能为空")
    private String bookId;

    @Min(value = 1, message = "评分最低为1")
    @Max(value = 5, message = "评分最高为5")
    private Integer rating;

    @NotBlank(message = "评论内容不能为空")
    private String content;

    private Boolean anonymous = false;
}