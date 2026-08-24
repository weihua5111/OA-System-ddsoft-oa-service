package org.flowengine.workflow.application.model.request;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 模型XML保存请求
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@Schema(description = "模型XML保存请求")
public class ModelXmlSaveRequest {

    @Schema(description = "模型XML")
    private String xml;

    @Schema(description = "SVG缩略图")
    private String svgXml;
}
