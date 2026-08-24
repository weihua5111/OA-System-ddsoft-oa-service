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
}