package org.flowengine.community.application.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 微博发布 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "微博发布DTO")
public class WeiboPublishDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Size(max = 200, message = "标题长度不能超过200")
    @Schema(description = "标题")
    private String title;

    @Schema(description = "内容")
    private String content;

    @Schema(description = "附件URLs")
    private String fileUrls;

    @Schema(description = "@用户ID列表")
    private String atUserIds;

    @Schema(description = "标签")
    private String tags;
}
