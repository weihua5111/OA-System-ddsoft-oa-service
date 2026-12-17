package org.flowengine.studio.domain.model.entity;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 20261216-chenweihua-Studio 本地模板（页面模板 / 组件模板）。
 *
 * <p>对应表 fe_studio_template。「另存为模板」与模板市场安装写的是同一张表：
 * 前者 source=local，后者 source=market；模板内容以 JSON 原文存 content，后端不解析。</p>
 *
 * <p>为什么不给 id 加 Jackson 2 的 ToStringSerializer：HTTP 序列化走 Jackson 3，
 * 那个注解会被静默忽略，全局 Number→String 已经覆盖装箱 Long。</p>
 */
@Data
@Accessors(chain = true)
public class StudioTemplate implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID（雪花ID） */
    private Long id;

    /** 模板名称 */
    private String name;

    /** 模板范围：page=整页 / component=组件子树 */
    private String scope;

    /** 描述 */
    private String description;

    /** 封面图地址，空串表示无封面 */
    private String cover;

    /** 模板内容 JSON 原文 */
    private String content;

    /** 来源：local=本实例另存 / market=市场安装 */
    private String source;

    /** 市场商品 ID；本地模板为空串 */
    private String itemId;

    /** 版本；市场模板为安装时的版本 */
    private String version;

    /** 市场最新版本；只提示，不覆盖本地模板 */
    private String latestVersion;

    /** 状态：active=可用 / off=停用 */
    private String status;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
