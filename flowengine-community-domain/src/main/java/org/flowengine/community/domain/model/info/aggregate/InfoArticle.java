package org.flowengine.community.domain.model.info.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * InfoArticle（domain 模型）。
 *
 * <p>字段与 infrastructure 的 InfoArticlePO 一一对应，
 * 使 application 层的 BeanUtil.copyProperties / VO 转换行为保持原样。</p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InfoArticle {

    private Long id;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
    private String tenantCode;
    private String articleTitle;
    private String articleContent;
    private String moduleId;
    private String columnId;
    private String classId;
    private String userId;
    private String userName;
    private String userPhoto;
    private Integer readCount;
    private Integer likeCount;
    private Integer commentCount;
    private Integer shareCount;
    private String topFlag;
    private LocalDateTime topDate;
    private String eliteFlag;
    private LocalDateTime eliteDate;
    private String auditStatus;
    private LocalDateTime auditDate;
    private String auditUserId;
    private String auditRemark;
    private String bannerFlag;
    private String videoType;
    private String onlineVideo;
    private String videoUrl;
    private String special;
    private String classIfCation;
    private String catalogue;
    private String showCompanyUser;
    private String showCompanyDept;
    private String showCompanyRole;
    private String needAudit;
    private String auditUserList;
    private String link;
    private String color;
    private String image;
    private String keywords;
    private String description;
    private Integer weight;
    private LocalDateTime weightDate;
    private Integer hits;
    private String posid;
    private String customContentView;
    private String viewConfig;
    private LocalDateTime beginDate;
    private LocalDateTime endDate;
    private String coverType;
    private String tags;
    private String isSticky;
    private String appList;
    private String appType;
    private String activityFlag;
    private String releaseScope;
    private String coverBgType;
    private String coverBgColor;
    private String coverBgImage;
    private String selectArticle;
    private String files;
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
    private String commentSwitch;
    private String uploadWorksFlag;
    private String layoutStyle;
    private String selectedMenu;
    private String newVideoType;
    private String newVideoTypeContent;
}
