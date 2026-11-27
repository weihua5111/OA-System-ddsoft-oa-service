package org.flowengine.wiki.application.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 文档列表查询入参。
 * 20261127-chenweihua：mine=true 时按当前用户过滤（含草稿/归档），
 * order 只认 latest/hot，非法值由服务端回落 latest。
 */
@Data
public class ArticleQuery implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Integer pageNum;

    private Integer pageSize;

    /** 空间 id，空表示不限 */
    private String spaceId;

    /** 目录 id，空表示不限 */
    private String categoryId;

    /** 标题/正文关键词 */
    private String keyword;

    /** latest 最新 / hot 最热 */
    private String order;

    /** true 只看当前用户自己的文档（含未发布） */
    private Boolean mine;
}
