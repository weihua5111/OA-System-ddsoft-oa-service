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

    /** 阅读数 */
    private Integer readCount;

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
}