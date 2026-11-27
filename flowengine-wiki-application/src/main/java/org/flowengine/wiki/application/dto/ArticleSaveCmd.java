package org.flowengine.wiki.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 文档保存入参（新建 / 编辑 / 发布共用）。
 * 20261127-chenweihua：spaceId 只在新建时读取（编辑不允许跨空间搬家，否则目录树与计数全乱）；
 * changeNote 仅编辑时用于版本说明，新建忽略。
 */
@Data
@Schema(description = "文档保存入参")
public class ArticleSaveCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "所属空间 id（新建必填）")
    private String spaceId;

    @Schema(description = "所属目录 id（必填）")
    private String categoryId;

    @Schema(description = "标题，最长 200 字")
    private String title;

    @Schema(description = "摘要，留空则自动截取正文")
    private String summary;

    @Schema(description = "正文 HTML（服务端按白名单清洗）")
    private String content;

    @Schema(description = "标签，最多 5 个，每个最长 20 字")
    private List<String> tags;

    @Schema(description = "变更说明（版本记录用）")
    private String changeNote;
}
