package org.flowengine.admin.application.oa.project.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 20261107-chenweihua-日程附件（通用 OSS 上传返回的三要素）
 *
 * <p>ossId 用字符串：后端 Jackson 把数字序列化成字符串是全局约定，前端上传后拿到的也是字符串。</p>
 */
@Data
@Schema(description = "日程附件")
public class CalendarAttachmentDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "OSS对象ID")
    private String ossId;

    @Schema(description = "文件名")
    private String name;

    @Schema(description = "访问URL")
    private String url;
}
