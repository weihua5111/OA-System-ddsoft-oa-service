package org.flowengine.app.web.domain.bo;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.domain.BaseEntity;

import java.io.Serial;

/**
 * 下载记录业务对象
 */
@Data
@EqualsAndHashCode(callSuper = true)
@JsonIgnoreProperties(ignoreUnknown = true)
@Schema(description = "下载记录业务对象")
public class EcDownloadBo extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "主键ID，更新时必填")
    private Long id;

    @NotBlank(message = "文件名不能为空")
    @Size(max = 500, message = "文件名长度不能超过500个字符")
    @Schema(description = "文件名")
    private String name;

    @NotBlank(message = "下载地址不能为空")
    @Size(max = 2000, message = "下载地址长度不能超过2000个字符")
    @Schema(description = "下载地址")
    private String url;

    @Schema(description = "状态：downloading/completed/failed")
    private String status;

    @Schema(description = "进度百分比 0-100")
    private Integer progress;
}
