package org.flowengine.market.admin.domain.vo;

import lombok.Data;
import org.flowengine.market.admin.domain.entity.MarketSpecial;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 专题 VO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class MarketSpecialVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    private String id;

    /** 专题名称 */
    private String name;

    /** 标题 */
    private String title;

    /** 副标题 */
    private String subTitle;

    /** 图标URL */
    private String iconUrl;

    /** 封面图 */
    private String coverImage;

    /** 路由URL */
    private String routeUrl;

    /** 描述 */
    private String description;

    /** 内容 */
    private String content;

    /** 排序 */
    private Integer sortOrder;

    /** 状态: 0-停用 1-启用 */
    private String status;

    /** 浏览数 */
    private Integer viewCount;

    /** 点赞数 */
    private Integer likeCount;

    /** 是否启用权限: 0-否 1-是 */
    private String enableAuth;

    /** 权限部门ID列表(逗号分隔) */
    private String authDeptIds;

    /** 权限用户ID列表(逗号分隔) */
    private String authUserIds;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /**
     * 从实体转换
     */
    public static MarketSpecialVo fromEntity(MarketSpecial entity) {
        if (entity == null) {
            return null;
        }
        MarketSpecialVo vo = new MarketSpecialVo();
        vo.setId(entity.getId());
        vo.setName(entity.getName());
        vo.setTitle(entity.getTitle());
        vo.setSubTitle(entity.getSubTitle());
        vo.setIconUrl(entity.getIconUrl());
        vo.setCoverImage(entity.getCoverImage());
        vo.setRouteUrl(entity.getRouteUrl());
        vo.setDescription(entity.getDescription());
        vo.setContent(entity.getContent());
        vo.setSortOrder(entity.getSortOrder());
        vo.setStatus(entity.getStatus());
        vo.setViewCount(entity.getViewCount());
        vo.setLikeCount(entity.getLikeCount());
        vo.setEnableAuth(entity.getEnableAuth());
        vo.setAuthDeptIds(entity.getAuthDeptIds());
        vo.setAuthUserIds(entity.getAuthUserIds());
        vo.setCreateBy(entity.getCreateBy());
        vo.setCreateTime(entity.getCreateTime());
        vo.setUpdateBy(entity.getUpdateBy());
        vo.setUpdateTime(entity.getUpdateTime());
        return vo;
    }
}
