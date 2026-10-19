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
 * 录音记录业务对象
 */
@Data
@EqualsAndHashCode(callSuper = true)
@JsonIgnoreProperties(ignoreUnknown = true)
@Schema(description = "录音记录业务对象")
public class EcAudioRecordBo extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "主键ID")
    private Long id;

    @NotBlank(message = "录音文件名不能为空")
    @Size(max = 500, message = "录音文件名长度不能超过500个字符")
    @Schema(description = "录音文件名")
    private String name;

    @NotBlank(message = "录音路径不能为空")
    @Size(max = 2000, message = "录音路径长度不能超过2000个字符")
    @Schema(description = "对象存储 URL 或本机绝对路径")
    private String path;

    @Schema(description = "时长（秒）")
    private Integer duration;

    @Schema(description = "大小（字节）")
    private Long size;

    @Schema(description = "存储类型：local/oss")
    private String storageType;

    @Schema(description = "页码")
    private Integer pageNum;

    @Schema(description = "页码（兼容命名）")
    private Integer pageNo;

    @Schema(description = "每页条数")
    private Integer pageSize;
}
