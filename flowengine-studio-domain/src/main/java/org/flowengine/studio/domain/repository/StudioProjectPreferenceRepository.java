package org.flowengine.studio.domain.repository;

import org.flowengine.studio.domain.model.entity.StudioProjectPreference;

import java.util.List;

/**
 * Studio 项目级偏好仓储（文档 35 §3.2.3）
 *
 * 开发日期：2026-09-30
 * 作者：chenweihua
 */
public interface StudioProjectPreferenceRepository {

    /** 某项目的全部未删偏好（GET /studio/preference/project/{projectId}） */
    List<StudioProjectPreference> selectListByProject(Long projectId);

    /**
     * 原子保存偏好：已存在（未删）则覆盖 value + 审计字段，否则新增。
     * <p>
     * 20260930-chenweihua：由 PostgreSQL ON CONFLICT 保证并发安全，
     * 替代「先查后写」的两段式；调用方无需关心该键是否已存在。
     *
     * @return 影响行数，恒为 1
     */
    int save(StudioProjectPreference entity);

    /** 逻辑删除单键偏好 */
    int deleteByProjectAndKey(Long projectId, String key);
}