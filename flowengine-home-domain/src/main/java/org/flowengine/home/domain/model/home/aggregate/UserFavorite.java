package org.flowengine.home.domain.model.home.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 用户收藏聚合根（领域模型）。
 *
 * <p>DDD 视角：{@code (收藏者用户, 被收藏用户)} 是天然的唯一键，独立聚合。
 * 收藏名称冗余存储便于列表展示，但不作为聚合行为触发条件。
 *
 * @author 陈伟华
 * @since 2026-09-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserFavorite implements Serializable {

    private Long id;

    /** 收藏者用户 ID */
    private String userId;

    /** 被收藏用户 ID */
    private String favoriteUserId;

    /** 被收藏用户显示名称（冗余存储） */
    private String favoriteUserName;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    private String delFlag;

    private String tenantCode;
}
