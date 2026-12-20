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
     * 原子批量保存偏好：已存在（未删）则覆盖 value + 审计字段，否则新增。
     * <p>
     * 由 PostgreSQL ON CONFLICT 保证并发安全，
     * 替代「先查后写」的两段式；调用方无需关心该键是否已存在。
     * <p>
     * 整批一次往返，调用方不得传入重复键。
     *
     * @return 影响行数
     */
    int saveBatch(List<StudioProjectPreference> entities);

    /** 逻辑删除单键偏好 */
    int deleteByProjectAndKey(Long projectId, String key);

    /**
     * 删项目时级联逻辑删除该项目下全部偏好。
     *
     * 偏好是「这个项目曾经怎么摆的界面」，项目没了就没有载体；
     * 留着不仅是无主数据，还会让下一个同名项目继承上一个项目的布局。
     *
     * @return 影响行数
     */
    int deleteByProjectId(Long projectId);
}