package org.flowengine.community.application.info.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 信息文章保存 DTO（发布/编辑共用，字段对齐旧系统发布表单）
 * <p>
 * 编辑时传入 id；发布时 id 为空由服务端生成。
 *
 * @author flowengine
 * @since JDK 25
 */
@Getter
@Setter
@Schema(description = "信息文章保存")
public class InfoArticleSaveDTO {

    /** 文章ID（编辑时必传，发布时为空） */
    @Schema(description = "文章ID")
    private Long id;

    /** 文章标题 */
    @NotBlank(message = "文章标题不能为空")
    @Size(max = 200, message = "文章标题长度不能超过200")
    @Schema(description = "文章标题", requiredMode = Schema.RequiredMode.REQUIRED)
    private String articleTitle;

    /** 文章正文（富文本HTML） */
    @NotBlank(message = "文章内容不能为空")
    @Schema(description = "文章正文", requiredMode = Schema.RequiredMode.REQUIRED)
    private String articleContent;

    /** 模块ID */
    @Schema(description = "模块ID")
    private String moduleId;

    /** 栏目ID（文章归属栏目，列表/权限的顶级分组） */
    @Schema(description = "栏目ID")
    private String columnId;

    /** 分类ID（栏目下的分类） */
    @Schema(description = "分类ID")
    private String classId;

    /** 视频类型（非空即视频文章，如online） */
    @Schema(description = "视频类型")
    private String videoType;

    /** 在线视频地址 */
    @Schema(description = "在线视频地址")
    private String onlineVideo;

    /** 视频文件URL */
    @Schema(description = "视频文件URL")
    private String videoUrl;

    /** 所属专题ID */
    @Schema(description = "所属专题ID")
    private String special;

    /** 文章分类关键词/归类 */
    @Schema(description = "文章分类关键词")
    private String classIfCation;

    /** 目录/汇编标识 */
    @Schema(description = "目录/汇编标识")
    private String catalogue;

    /** 轮播标志（0否 1是，发布时置为首页轮播） */
    @Schema(description = "轮播标志")
    private String bannerFlag;

    /** 是否需要审核（0直接发布 1待审核；默认1） */
    @Schema(description = "是否需要审核")
    private String needAudit;

    /** 指定审核人列表(JSON) */
    @Schema(description = "指定审核人列表")
    private String auditUserList;

    /** 可见用户白名单(JSON，逗号分隔ID)，为空表示全员可见 */
    @Schema(description = "可见用户白名单")
    private String showCompanyUser;

    /** 可见部门白名单(JSON) */
    @Schema(description = "可见部门白名单")
    private String showCompanyDept;

    /** 可见角色白名单(JSON) */
    @Schema(description = "可见角色白名单")
    private String showCompanyRole;

    // ========== 20260826-对齐旧表 cms_article 字段补回 ==========

    /** 外部链接（外链文章，填了则前端直接跳转） */
    @Schema(description = "外部链接")
    private String link;

    /** 标题颜色 */
    @Schema(description = "标题颜色")
    private String color;

    /** 封面图URL */
    @Schema(description = "封面图URL")
    private String image;

    /** 关键字（SEO，逗号分隔） */
    @Schema(description = "关键字")
    private String keywords;

    /** 描述/摘要 */
    @Schema(description = "描述/摘要")
    private String description;

    /** 权重（越大越靠前） */
    @Schema(description = "权重")
    private Integer weight;

    /** 权重期限 */
    @Schema(description = "权重期限")
    private LocalDateTime weightDate;

    /** 点击数（与 readCount 同义，保留旧字段名以兼容旧接口） */
    @Schema(description = " 点击数")
    private Integer hits;

    /** 推荐位（逗号分隔：1首页焦点图 2栏目页推荐） */
    @Schema(description = "推荐位")
    private String posid;

    /** 自定义内容视图 */
    @Schema(description = "自定义内容视图")
    private String customContentView;

    /** 视图参数（JSON） */
    @Schema(description = "视图参数")
    private String viewConfig;

    /** 生效开始时间 */
    @Schema(description = "生效开始时间")
    private LocalDateTime beginDate;

    /** 生效结束时间 */
    @Schema(description = "生效结束时间")
    private LocalDateTime endDate;

    // ========== 20260826-对齐旧 article_info 字段（按发布文章图截图 1:1 还原） ==========

    /** 封面类型（none/attach/big/three/cover_big/title_h/comment_open/comment_close） */
    @Schema(description = "封面类型")
    private String coverType;

    /** 标签（JSON 数组） */
    @Schema(description = "标签")
    private String tags;

    /** 置顶滚动（0否 1是） */
    @Schema(description = "置顶滚动")
    private String isSticky;

    /** 选择应用（JSON 数组） */
    @Schema(description = "选择应用")
    private String appList;

    /** 应用样式 */
    @Schema(description = "应用样式")
    private String appType;

    /** 活动标志（0否 1是） */
    @Schema(description = "活动标志")
    private String activityFlag;

    /** 发布范围（public/dept/role/user） */
    @Schema(description = "发布范围")
    private String releaseScope;

    /** 封面背景类型（1颜色 2图片） */
    @Schema(description = "封面背景类型")
    private String coverBgType;

    /** 封面背景颜色 */
    @Schema(description = "封面背景颜色")
    private String coverBgColor;

    /** 封面背景图片URL */
    @Schema(description = "封面背景图片URL")
    private String coverBgImage;

    /** 关联文章ID */
    @Schema(description = "关联文章ID")
    private String selectArticle;

    /** 附件列表（JSON 数组） */
    @Schema(description = "附件列表")
    private String files;

    // ========== 20260826-活动/视频联动字段 ==========
    /** 活动名称 */
    @Schema(description = "活动名称")
    private String activityName;
    /** 活动地点 */
    @Schema(description = "活动地点")
    private String activityLocation;
    /** 活动开始时间（ISO） */
    @Schema(description = "活动开始时间")
    private String activityStart;
    /** 活动结束时间（ISO） */
    @Schema(description = "活动结束时间")
    private String activityEnd;
    /** 活动奖励 */
    @Schema(description = "活动奖励")
    private String activityReward;
    /** 最多参与人数 */
    @Schema(description = "最多参与人数")
    private Integer activityMaxJoin;
    /** 活动报名截止时间 */
    @Schema(description = "活动报名截止时间")
    private String activityJoinDeadline;
    /** 视频封面图 */
    @Schema(description = "视频封面图")
    private String videoCover;
    /** 视频时长（秒） */
    @Schema(description = "视频时长")
    private Integer videoDuration;
    /** 视频简介 */
    @Schema(description = "视频简介")
    private String videoIntro;

    // ========== 20260827-二次对齐旧 article_info 字段（评论/活动作品/视频级联）==========

    /** 评论开关（0开 1关，独立于 needAudit） */
    @Schema(description = "评论开关（0开 1关）")
    private String commentSwitch;

    /** 活动允许上传作品（0否 1是） */
    @Schema(description = "活动允许上传作品（0否 1是）")
    private String uploadWorksFlag;

    /** 视频详情样式（样式1/样式2） */
    @Schema(description = "视频详情样式")
    private String layoutStyle;

    /** 视频选择菜单ID */
    @Schema(description = "视频选择菜单ID")
    private String selectedMenu;

    /** 视频类型（1本地上传 2第三方嵌入 3轮播图） */
    @Schema(description = "视频类型（1本地上传 2第三方嵌入 3轮播图）")
    private String newVideoType;

    /** 视频类型内容（本地上传URL/第三方嵌入链接/轮播图ID） */
    @Schema(description = "视频类型内容")
    private String newVideoTypeContent;
}