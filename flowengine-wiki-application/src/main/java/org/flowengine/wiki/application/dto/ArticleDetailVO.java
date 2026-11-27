package org.flowengine.wiki.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;

/**
 * 文档详情：列表行 + 正文 HTML。
 * 20261127-chenweihua：content 是清洗后的 HTML，前端 v-html 渲染；
 * contentText（检索用纯文本）不外发，避免把正文传两遍。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "文档详情")
public class ArticleDetailVO extends ArticleVO {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "正文 HTML（已清洗）")
    private String content;
}
