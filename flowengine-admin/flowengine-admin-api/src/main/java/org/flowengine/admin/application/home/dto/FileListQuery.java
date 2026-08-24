package org.flowengine.admin.application.home.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 文件列表查询参数
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "文件列表查询参数")
public class FileListQuery implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "文件列表类型: shareToMe=分享给我的, myShare=我分享的")
    private String type;

    @Schema(description = "页码")
    private Integer pageNum = 1;

    @Schema(description = "每页数量")
    private Integer pageSize = 10;
}
