package org.flowengine.studio.domain.repository;

import org.flowengine.studio.domain.model.entity.StudioUserPreference;

import java.util.List;

/**
 * Studio 用户偏好仓储（文档 35 §3.2.3）
 *
 * 开发日期：2026-09-30
 * 作者：chenweihua
 */
public interface StudioUserPreferenceRepository {

    /** 某用户的全部未删偏好（GET /studio/preference/user） */
    List<StudioUserPreference> selectListByUser(Long userId);

    /**
     * 原子批量保存偏好：已存在（未删）则覆盖 value + 审计字段，否则新增。
     * <p>
     * 由 PostgreSQL ON CONFLICT 保证并发安全，
     * 替代「先查后写」的两段式；调用方无需关心该键是否已存在。
     * <p>
     * 整批一次往返，调用方不得传入重复键。
     *
     * @return 影响行数
     */
    int saveBatch(List<StudioUserPreference> entities);

    /** 逻辑删除单键偏好（恢复默认值） */
    int deleteByUserAndKey(Long userId, String key);
}