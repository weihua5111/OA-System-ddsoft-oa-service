package org.flowengine.admin.domain.model.business.special.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 服务专题 / 办事专题 / 系统专题 统一实体
 *
 * @author ChenWeihua
 */
@Data
@Accessors(chain = true)
public class SpecialPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 专题名称 */
    private String name;

    /** 标题 */
    private String title;

    /** 副标题 */
    private String subTitle;

    /** 专题简介/摘要 */
    private String synopsis;

    /** 图标URL */
    private String iconUrl;

    /** 封面图 */
    private String coverImage;

    /** 路径URL */
    private String routeUrl;

    /** 描述 */
    private String description;

    /** 内容（富文本/HTML） */
    private String content;

    /** 排序号 */
    private Integer sortOrder;

    /** 状态: 1-启用 0-禁用 */
    private String status;

    /** 浏览次数 */
    private Integer viewCount;

    /** 点赞次数 */
    private Integer likeCount;

    /** 学习人数 */
    private Integer studyCount;

    /** 专题标签1 */
    private String labelOne;

    /** 专题标签2 */
    private String labelTwo;

    /** 专题标签3 */
    private String labelTree;

    /** 作者名称 */
    private String author;

    /** 作者头像 */
    private String authorAvatar;

    /** 作者签名 */
    private String authorSignature;

    /** 粉丝数 */
    private Integer followerCount;

    /** 关注数 */
    private Integer followingCount;

    /** 分类编码: recommend-推荐, latest-最新, hot-热门 */
    private String classifyCode;

    /** 是否启用权限控制 */
    private String enableAuth;

    /** 授权部门ID列表（逗号分隔） */
    private String authDeptIds;

    /** 授权用户ID列表（逗号分隔） */
    private String authUserIds;

    /** 审核状态: pending-待审核, approved-已通过, rejected-已拒绝 */
    private String auditStatus;

    /** 审核意见 */
    private String auditRemark;

    @TableField(exist = false)
    private List<SpecialUserPO> specialUserList;

    @TableField(exist = false)
    private List<SpecialOfficePO> specialOfficeList;

    @TableField(exist = false)
    private List<SpecialRolePO> specialRoleList;

    @TableField(exist = false)
    private List<SpecialDataFilePO> dataFileList;

    @TableField(exist = false)
    private Boolean isCollected;

    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    private String delFlag;

    private String tenantCode;

    // ==================== 常量 ====================
    public static final String TYPE_SERVICE = "service";
    public static final String TYPE_WORK = "work";
    public static final String TYPE_APP = "app";

    public static final String STATUS_ENABLED = "1";
    public static final String STATUS_DISABLED = "0";

    public static final String AUDIT_STATUS_PENDING = "pending";
    public static final String AUDIT_STATUS_APPROVED = "approved";
    public static final String AUDIT_STATUS_REJECTED = "rejected";
}
