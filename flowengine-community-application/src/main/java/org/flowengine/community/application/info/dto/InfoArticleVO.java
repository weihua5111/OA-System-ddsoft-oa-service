package org.flowengine.community.application.info.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

/**
 * 信息文章 VO（列表项/详情共用，字段对齐前端展示需求）
 *
 * @author flowengine
 * @since JDK 25
 */
@Getter
@Setter
@Schema(description = "信息文章")
public class InfoArticleVO {

    /** 文章ID */
    private Long id;

    /** 文章标题 */
    private String articleTitle;

    /** 文章正文（富文本HTML，列表接口不返回以节省流量） */
    private String articleContent;

    /** 模块ID */
    private String moduleId;

    /** 栏目ID */
    private String columnId;

    /** 栏目名称（join 展示用） */
    private String columnName;

    /** 分类ID */
    private String classId;

    /** 分类名称 */
    private String className;

    /** 发布用户ID */
    private String userId;

    /** 发布用户名 */
    private String userName;

    /** 发布用户头像URL */
    private String userPhoto;

    /**
     * 发布人所属部门名称。
     * <p>文章表本身不存部门（info_article 只有 show_company_dept 可见范围），需按发布人
     * 回查 sys_user.dept_id → sys_dept.dept_name；查不到时为 null，前端不展示该行。</p>
     */
    private String deptName;

    /** 阅读数 */
    private Integer readCount;

    /** 当前登录用户是否已读（列表接口按 info_article_read 实时判定；未登录时为 false） */
    private Boolean readFlag;

    /** 点赞数 */
    private Integer likeCount;

    /** 评论数 */
    private Integer commentCount;

    /** 分享数 */
    private Integer shareCount;

    /** 置顶标志 */
    private String topFlag;

    /** 置顶时间 */
    private java.time.LocalDateTime topDate;

    /** 加精标志 */
    private String eliteFlag;

    /** 加精时间 */
    private java.time.LocalDateTime eliteDate;

    /** 审核状态 */
    private String auditStatus;

    /** 审核时间 */
    private java.time.LocalDateTime auditDate;

    /** 审核人ID */
    private String auditUserId;

    /** 审核意见 */
    private String auditRemark;

    /** 轮播标志 */
    private String bannerFlag;

    /** 视频类型 */
    private String videoType;

    /** 在线视频地址 */
    private String onlineVideo;

    /** 视频文件URL */
    private String videoUrl;

    /** 所属专题ID */
    private String special;

    /** 文章分类关键词 */
    private String classIfCation;

    /** 目录/汇编标识 */
    private String catalogue;

    /** 是否需要审核 */
    private String needAudit;

    /** 指定审核人列表(JSON) */
    private String auditUserList;

    /** 创建人ID */
    private String createBy;

    /** 创建人姓名（join sys_user 展示） */
    private String createByName;

    /** 创建时间 */
    private java.time.LocalDateTime createTime;

    /** 更新时间 */
    private java.time.LocalDateTime updateTime;

    /** 逻辑删除标志 */
    private String delFlag;

    /** 当前登录用户是否已点赞（1是 0否） */
    private String likeFlag;

    /** 当前登录用户是否已收藏（1是 0否） */
    private String collectionFlag;

    // ========== 20260826-对齐旧表 cms_article 字段补回（VO 透出，前端可直接消费）==========

    /** 外部链接 */
    private String link;

    /** 标题颜色 */
    private String color;

    /** 封面图URL */
    private String image;

    /** 关键字（逗号分隔） */
    private String keywords;

    /** 描述/摘要 */
    private String description;

    /** 权重 */
    private Integer weight;

    /** 权重期限 */
    private java.time.LocalDateTime weightDate;

    /** 点击数（与 readCount 同义，保留旧字段名） */
    private Integer hits;

    /** 推荐位（逗号分隔） */
    private String posid;

    /** 自定义内容视图 */
    private String customContentView;

    /** 视图参数（JSON） */
    private String viewConfig;

    /** 生效开始时间 */
    private java.time.LocalDateTime beginDate;

    /** 生效结束时间 */
    private java.time.LocalDateTime endDate;

    // ========== 20260826-对齐旧 article_info 字段（VO 透出，前端可直接消费） ==========

    /** 封面类型 */
    private String coverType;

    /** 标签（JSON 数组） */
    private String tags;

    /** 置顶滚动 */
    private String isSticky;

    /** 选择应用（JSON 数组） */
    private String appList;

    /** 应用样式 */
    private String appType;

    /** 活动标志 */
    private String activityFlag;

    /** 发布范围 */
    private String releaseScope;

    /**
     * 可见范围明细（逗号分隔的用户/部门/角色ID）。
     * <p>发布表单按「指定人员/部门/角色」选择，编辑回显必须拿到这三串 id，
     * 之前 VO 里没有，编辑弹框一打开可见范围就空了（保存时又会整串覆盖回去）。</p>
     */
    private String showCompanyUser;

    /** 可见部门ID串（逗号分隔） */
    private String showCompanyDept;

    /** 可见角色ID串（逗号分隔） */
    private String showCompanyRole;

    /** 封面背景类型 */
    private String coverBgType;

    /** 封面背景颜色 */
    private String coverBgColor;

    /** 封面背景图片URL */
    private String coverBgImage;

    /** 关联文章ID */
    private String selectArticle;

    /** 附件列表（JSON 数组） */
    private String files;

    // ========== 20260826-活动/视频联动字段 ==========
    private String activityName;
    private String activityLocation;
    private String activityStart;
    private String activityEnd;
    private String activityReward;
    private Integer activityMaxJoin;
    private String activityJoinDeadline;
    private String videoCover;
    private Integer videoDuration;
    private String videoIntro;

    // ========== 20260827-二次对齐旧 article_info 字段（评论/活动作品/视频级联）==========
    private String commentSwitch;
    private String uploadWorksFlag;
    private String layoutStyle;
    private String selectedMenu;
    private String newVideoType;
    private String newVideoTypeContent;
}