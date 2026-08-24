package org.flowengine.community.infrastructure.community.persistence;

import com.baomidou.mybatisplus.annotation.*;
import java.io.Serial;
import java.time.LocalDateTime;

/**
 * 转发文章PO - 对应表 forward_articles
 */
@TableName("forward_articles")
public class ForwardArticlesPO {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 用户ID */
    private String userId;

    /** 用户名 */
    private String userName;

    /** 用户头像 */
    private String userPhoto;

    /** 文章ID */
    private String articleId;

    /** 文章标题 */
    private String articleTitle;

    /** 转发内容 */
    private String forwardContent;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 租户编码 */
    private String tenantCode;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getUserName() {
        return userName;
    }

    public void setUserName(String userName) {
        this.userName = userName;
    }

    public String getUserPhoto() {
        return userPhoto;
    }

    public void setUserPhoto(String userPhoto) {
        this.userPhoto = userPhoto;
    }

    public String getArticleId() {
        return articleId;
    }

    public void setArticleId(String articleId) {
        this.articleId = articleId;
    }

    public String getArticleTitle() {
        return articleTitle;
    }

    public void setArticleTitle(String articleTitle) {
        this.articleTitle = articleTitle;
    }

    public String getForwardContent() {
        return forwardContent;
    }

    public void setForwardContent(String forwardContent) {
        this.forwardContent = forwardContent;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }

    public String getTenantCode() {
        return tenantCode;
    }

    public void setTenantCode(String tenantCode) {
        this.tenantCode = tenantCode;
    }
}
