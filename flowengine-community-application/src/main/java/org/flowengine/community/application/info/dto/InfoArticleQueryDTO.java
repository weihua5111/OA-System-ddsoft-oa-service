package org.flowengine.community.application.info.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

/**
 * 信息文章查询 DTO（GET 分页查询入参，字段对齐旧前端列表筛选）
 *
 * @author flowengine
 * @since JDK 25
 */
@Getter
@Setter
@Schema(description = "信息文章查询")
public class InfoArticleQueryDTO {

    /** 关键词（标题模糊匹配） */
    @Schema(description = "关键词")
    private String keyword;

    /** 栏目ID */
    @Schema(description = "栏目ID")
    private String columnId;

    /** 分类ID */
    @Schema(description = "分类ID")
    private String classId;

    /** 发布用户ID（查"我的文章"时使用） */
    @Schema(description = "发布用户ID")
    private String userId;

    /**
     * 发布人姓名（模糊匹配，管理端筛选用）。
     * <p>管理页筛选栏里有「发布人」输入框，此前后端没有对应条件，填什么都不起作用；
     * 姓名取 sys_user.nick_name，与列表列展示同一来源。</p>
     */
    @Schema(description = "发布人姓名（模糊）")
    private String userName;

    /** 审核状态：0待审 1通过 2拒绝（queryType=manage 时生效） */
    @Schema(description = "审核状态")
    private String auditStatus;

    /** 置顶标志 */
    @Schema(description = "置顶标志")
    private String topFlag;

    /** 加精标志 */
    @Schema(description = "加精标志")
    private String eliteFlag;

    /** 轮播标志（1=查询轮播图数据） */
    @Schema(description = "轮播标志")
    private String bannerFlag;

    /** 视频过滤：1查视频文章 0查图文文章 空=不限 */
    @Schema(description = "视频过滤：1视频 0图文")
    private String videoFlag;

    /** 专题ID（专题详情页文章列表） */
    @Schema(description = "专题ID")
    private String special;

    /**
     * 阅读状态过滤：1=当前用户已读 0=未读 空=不限。
     * <p>列表页顶部「未阅/已阅」tab 用，按 info_article_read 判定，只作用于当前登录用户。</p>
     */
    @Schema(description = "阅读状态过滤：1已读 0未读")
    private String readFlag;

    /** 收藏过滤：1=当前用户已收藏 0=未收藏 空=不限（列表页「收藏」tab 用） */
    @Schema(description = "收藏过滤：1已收藏 0未收藏")
    private String collectFlag;

    /**
     * 生效期过滤：1=已过生效结束时间 0=未过期（含长期有效） 空=不限。
     * <p>过期判据是 end_date 早于当前时间；end_date 为空表示长期有效，不算过期。</p>
     */
    @Schema(description = "生效期过滤：1已过期 0未过期")
    private String expiredFlag;

    /**
     * 查询类型：portal=门户（默认，仅可见已通过文章，且过滤发布可见范围）、
     * manage=管理端（按审核状态查）、all=不限
     */
    @Schema(description = "查询类型：portal/manage/all")
    private String queryType;

    /** 页码（从1开始） */
    @Schema(description = "页码")
    private int pageNo;

    /** 每页条数（上限见 MAX_PAGE_SIZE） */
    @Schema(description = "每页条数")
    private int pageSize;
}