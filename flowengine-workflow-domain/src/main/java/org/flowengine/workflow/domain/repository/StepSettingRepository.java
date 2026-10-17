package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.definition.StepSetting;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * 步骤配置仓储端口 —— application 层通过此接口操作步骤配置数据。
 *
 * <p>取代原 application 层的 StepSettingLegacyRepository，将 Mapper/PO 依赖
 * 下沉到 infrastructure 层的 StepSettingRepositoryAdapter 实现。
 *
 * <p>设计原则：
 * <ul>
 *   <li>暴露语义方法，不暴露 mapper</li>
 *   <li>缺参数一律返回空 Optional 或空 list，不抛异常</li>
 *   <li>Mapper 抛 SQL 异常由 Adapter 捕获后 log warn 返回空，不冒泡到 application 层</li>
 * </ul>
 *
 * @author 陈伟华
 * @date 2026-09-04
 */
public interface StepSettingRepository {

    // ===== 单条查询 =====

    Optional<StepSetting> findOne(String modelId, Integer procVersion, String stepId);

    Optional<StepSetting> findLatest(String modelId, String stepId);

    // ===== 批量查询 =====

    List<StepSetting> listByModelVersion(String modelId, Integer procVersion);

    List<StepSetting> listActive(String modelId);

    List<StepSetting> listByModelVersionAndStepIds(String modelId, Integer procVersion, List<String> stepIds);

    List<String> listActiveStepIds(String modelId);

    /**
     * 列出指定版本下已配置的 stepId（去重）。
     *
     * <p>20261016-chenweihua：{@link #listActiveStepIds(String)} 内部硬编码 {@code MAX(proc_version)}，
     * 返回的是全版本并集，会让调用方把别的版本才有的步骤误判为"本版本已配置"。
     * 编辑器按版本打开时必须走本方法。</p>
     *
     * @param modelId     模型ID
     * @param procVersion 版本号
     * @return 该版本下的 stepId 列表，按 stepId 升序
     */
    List<String> listActiveStepIds(String modelId, Integer procVersion);

    // ===== 写操作 =====

    int insertDraft(StepSetting stepSetting);

    int updateById(StepSetting stepSetting);

    int batchUpsert(List<StepSetting> stepSettings);

    int softDelete(String modelId, Integer procVersion, String stepId);

    int hardDeleteByModelId(String modelId);

    int hardDeleteByModelVersion(String modelId, Integer procVersion);

    int copyFromVersion(String srcModelId, Integer srcProcVersion,
                       String targetModelId, Integer targetProcVersion,
                       String operatorId);

    // ===== 杂项 =====

    Integer maxProcVersion(String modelId);

    LocalDateTime maxUpdateTime(String modelId);

    LocalDateTime maxUpdateTimeByVersion(String modelId, Integer procVersion);

    List<StepSetting> findByModelAndVersion(String modelId, Integer procVersion);
}
