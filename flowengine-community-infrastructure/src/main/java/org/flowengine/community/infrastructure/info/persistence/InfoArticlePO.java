package org.flowengine.community.infrastructure.info.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import org.flowengine.community.infrastructure.community.persistence.CommunityBasePO;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 信息文章表（对齐旧表 article_info）
 * <p>
 * 信息平台核心主表：文章 + 运营属性 + 发布可见范围，1:1 对齐旧表语义。
 * 轮播不建独立表：用 bannerFlag + createTime 倒序取前 N 条；
 * 视频不建独立表：用 videoType/onlineVideo/videoUrl 标记。
 *
 * @author flowengine
 * @since JDK 25
 */
@Getter
@Setter
@TableName("info_article")
public class InfoArticlePO extends CommunityBasePO {

    /** 文章标题 */
    private String articleTitle;

    /** 文章正文（富文本HTML） */
    private String articleContent;

    /** 模块ID */
    private String moduleId;

    /** 栏目ID */
    private String columnId;

    /** 分类ID */
    private String classId;

    /** 发布用户ID */
    private String userId;

    /** 发布用户名 */
    private String userName;

    /** 发布用户头像URL */
    private String userPhoto;

    /** 阅读数（冗余计数，阅读记录表去重） */
    private Integer readCount;

    /** 点赞数（冗余计数） */
    private Integer likeCount;

    /** 评论数（冗余计数） */
    private Integer commentCount;

    /** 分享数（冗余计数） */
    private Integer shareCount;

    /** 置顶标志(0否 1是) */
    private String topFlag;

    /** 置顶时间 */
    private LocalDateTime topDate;

    /** 加精标志(0否 1是) */
    private String eliteFlag;

    /** 加精时间 */
    private LocalDateTime eliteDate;

    /** 审核状态(0待审 1通过 2拒绝) */
    private String auditStatus;

    /** 审核时间 */
    private LocalDateTime auditDate;

    /** 审核人ID */
    private String auditUserId;

    /** 审核意见 */
    private String auditRemark;

    /** 轮播标志(0否 1是，轮播数据源) */
    private String bannerFlag;

    /** 视频类型(非空即视频文章，如tudou/youku等) */
    private String videoType;

    /** 在线视频地址 */
    private String onlineVideo;

    /** 视频文件URL */
    private String videoUrl;

    /** 所属专题ID */
    private String special;

    /** 文章分类关键词/归类 */
    private String classIfCation;

    /** 目录/汇编标识 */
    private String catalogue;

    /** 可见用户白名单(JSON，逗号分隔ID)，为空表示全员可见 */
    private String showCompanyUser;

    /** 可见部门白名单(JSON) */
    private String showCompanyDept;

    /** 可见角色白名单(JSON) */
    private String showCompanyRole;

    /** 是否需要审核(0直接发布 1待审核)，配合栏目配置 */
    private String needAudit;

    /** 指定审核人列表(JSON) */
    private String auditUserList;

    // ========== 20260826-对齐旧表 cms_article 字段补回（100% 复用旧系统字段）==========

    /** 外部链接（CMS 外链文章，填了则直接跳转而非展示正文） */
    private String link;

    /** 标题颜色（red/green/blue/yellow/orange 或 hex） */
    private String color;

    /** 文章图片（封面图，独立于 articleContent 内的 img） */
    private String image;

    /** 关键字（SEO 标签，逗号分隔） */
    private String keywords;

    /** 描述/摘要（用于 SEO 和列表预览） */
    private String description;

    /** 权重（越大越靠前，配合 weightDate 期限使用，默认 0） */
    private Integer weight;

    /** 权重期限（超过此时间后 weight 自动失效） */
    private LocalDateTime weightDate;

    /** 点击数（与 readCount 冗余，旧 cms 字段名保留以对齐接口） */
    private Integer hits;

    /** 推荐位（多选，逗号分隔：1首页焦点图 2栏目页文章推荐） */
    private String posid;

    /** 自定义内容视图（自定义模板路径） */
    private String customContentView;

    /** 视图参数（JSON 字符串，配合 customContentView 使用） */
    private String viewConfig;

    /** 生效开始时间（NULL 表示立即生效） */
    private LocalDateTime beginDate;

    /** 生效结束时间（NULL 表示长期有效） */
    private LocalDateTime endDate;

    // ========== 20260826-对齐旧 article_info 字段（按发布文章图截图 1:1 还原）==========

    /** 封面类型（none无图 attach附图 big大图 three三图 cover_big封面大图 title_h标题横图 comment_open评论审批开 comment_close评论关闭） */
    private String coverType;

    /** 标签（JSON 数组：[{id,name}]，与 article_label_rel 关联） */
    private String tags;

    /** 置顶滚动（0否 1是，旧 article_info.isSticky） */
    private String isSticky;

    /** 选择应用（JSON 数组：[appId,...]，旧 article_info.appList） */
    private String appList;

    /** 应用样式（square方样式/circle圆样式/...） */
    private String appType;

    /** 活动标志（0否 1是，旧 article_info.activityFlag） */
    private String activityFlag;

    /** 发布范围（public公开 dept部门 role角色 user用户） */
    private String releaseScope;

    /** 封面背景类型（1颜色 2图片，旧 article_info.coverBackgroundType） */
    private String coverBgType;

    /** 封面背景颜色（hex，旧 article_info.coverBackgroundImageOrColour） */
    private String coverBgColor;

    /** 封面背景图片URL（与 coverBgColor 二选一） */
    private String coverBgImage;

    /** 关联文章ID（旧 article_info.selectArticle，多用于专题聚合） */
    private String selectArticle;

    /** 附件列表（JSON 数组：[{name,url,size,type}]） */
    private String files;

    // ========== 20260826-活动/视频联动字段 ==========
    /** 活动名称（启用活动时填写） */
    private String activityName;
    /** 活动地点 */
    private String activityLocation;
    /** 活动开始时间（ISO） */
    private String activityStart;
    /** 活动结束时间（ISO） */
    private String activityEnd;
    /** 活动奖励描述 */
    private String activityReward;
    /** 最多参与人数（0=不限） */
    private Integer activityMaxJoin;
    /** 活动报名截止时间（ISO） */
    private String activityJoinDeadline;
    /** 视频封面图URL */
    private String videoCover;
    /** 视频时长（秒） */
    private Integer videoDuration;
    /** 视频简介 */
    private String videoIntro;

    // ========== 20260827-二次对齐旧 article_info 字段（评论/活动作品/视频级联）==========

    /** 评论开关（0开 1关，旧 article_info.commentSwitch，独立于 needAudit 审核开关） */
    private String commentSwitch;

    /** 活动允许上传作品（0否 1是，旧 article_info.uploadWorksFlag） */
    private String uploadWorksFlag;

    /** 视频详情样式（样式1/样式2，旧 article_info.layoutStyle） */
    private String layoutStyle;

    /** 视频选择菜单ID（旧 article_info.selectedMenu，指向菜单树节点） */
    private String selectedMenu;

    /** 视频类型（1本地上传 2第三方嵌入 3轮播图，旧 article_info.newVideoType） */
    private String newVideoType;

    /** 视频类型内容（本地上传URL/第三方嵌入链接/轮播图ID，旧 article_info.newVideoTypeContent） */
    private String newVideoTypeContent;
}