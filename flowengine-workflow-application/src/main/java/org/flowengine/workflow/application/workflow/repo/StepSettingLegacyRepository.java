package org.flowengine.workflow.application.workflow.repo;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.infrastructure.workflow.mapper.StepSettingLegacyMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.StepSettingPO;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * 步骤配置 legacy 仓库 —— PR #5 复盘修复版。
 *
 * <p>关键变更（修复 PR #1~#4 的 BUG）：
 * <ul>
 *   <li>真实表名 = {@code fe_wf_step_setting_legacy}（PR #1 错写成 {@code fe_wf_step_setting}）</li>
 *   <li>所有读路径都加 {@code proc_version} 维度（对应 v3 的 4 元组主键之一）</li>
 *   <li>{@link #copyFromVersion} 替代 v3 {@code docRepo.copyFromVersion}</li>
 *   <li>{@link #listByModelVersion} 替代 v3 {@code docRepo.findAllByVersion}</li>
 * </ul>
 *
 * <p>Repository 设计原则：
 * <ul>
 *   <li>暴露"语义方法"（findLatest / listActive / copyFromVersion），不暴露 mapper</li>
 *   <li>缺参数（modelId / stepId / procVersion 任一为空）一律返回空 Optional 或空 list，不抛异常</li>
 *   <li>Mapper 抛 SQL 异常 → 捕获后 log warn 返回空，绝不把 SQL 异常冒泡到 Service 层
 *       （Service 层应负责业务语义校验，不应被 SQL 抖动干扰）</li>
 * </ul>
 *
 * @author weihua
 * @since 2026-08-05
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class StepSettingLegacyRepository {

    private final StepSettingLegacyMapper mapper;

    // ============================================================
    // 单条查询
    // ============================================================

    /**
     * 按 (model_id, proc_version, step_id) 取唯一未删除行（PR #5 修复：原只按 (model_id, step_id) 查）。
     * <p>命中 {@code uk_step_setting_model_ver_step} 唯一索引。
     */
    public Optional<StepSettingPO> findOne(String modelId, Integer procVersion, String stepId) {
        if (isBlank(modelId) || procVersion == null || isBlank(stepId)) {
            return Optional.empty();
        }
        try {
            return Optional.ofNullable(mapper.selectByModelVersionAndStepId(modelId, procVersion, stepId));
        } catch (Exception ex) {
            log.warn("[StepSetting] findOne SQL 异常: modelId={}, procVersion={}, stepId={}, err={}",
                    modelId, procVersion, stepId, ex.getMessage());
            return Optional.empty();
        }
    }

    /**
     * 按 (model_id, step_id) 取任意未删除版本中最新行（向后兼容：调用方不知道 proc_version）。
     * <p>用于兼容前端旧端点 + 流程启动时"按 stepId 找最新版本"。
     */
    public Optional<StepSettingPO> findLatest(String modelId, String stepId) {
        if (isBlank(modelId) || isBlank(stepId)) {
            return Optional.empty();
        }
        try {
            return Optional.ofNullable(mapper.selectLatestByModelIdAndStepId(modelId, stepId));
        } catch (Exception ex) {
            log.warn("[StepSetting] findLatest SQL 异常: modelId={}, stepId={}, err={}",
                    modelId, stepId, ex.getMessage());
            return Optional.empty();
        }
    }

    /**
     * 取某 (modelId, procVersion) 下所有未删除 step（按 step_id 排序）。
     */
    public List<StepSettingPO> listByModelVersion(String modelId, Integer procVersion) {
        if (isBlank(modelId) || procVersion == null) return Collections.emptyList();
        try {
            List<StepSettingPO> list = mapper.listByModelVersion(modelId, procVersion);
            return list == null ? Collections.emptyList() : list;
        } catch (Exception ex) {
            log.warn("[StepSetting] listByModelVersion SQL 异常: modelId={}, procVersion={}, err={}",
                    modelId, procVersion, ex.getMessage());
            return Collections.emptyList();
        }
    }

    /**
     * 取某 model 下所有 step（兼容 PR #1 的 listActive 旧调用）。
     * <p>实现：取该 model 最大的 proc_version 下所有 step。
     */
    public List<StepSettingPO> listActive(String modelId) {
        if (isBlank(modelId)) return Collections.emptyList();
        // 取最大 proc_version
        Integer maxVer = maxProcVersion(modelId);
        if (maxVer == null) return Collections.emptyList();
        return listByModelVersion(modelId, maxVer);
    }

    /**
     * 批量取 (modelId, procVersion) 下指定 stepIds 的配置（PR #1 batch-get 路径）。
     */
    public List<StepSettingPO> listByModelVersionAndStepIds(String modelId, Integer procVersion, List<String> stepIds) {
        if (isBlank(modelId) || procVersion == null) return Collections.emptyList();
        try {
            List<StepSettingPO> list = mapper.selectByModelVersionAndStepIds(modelId, procVersion, stepIds);
            return list == null ? Collections.emptyList() : list;
        } catch (Exception ex) {
            log.warn("[StepSetting] listByModelVersionAndStepIds SQL 异常: modelId={}, procVersion={}, err={}",
                    modelId, procVersion, ex.getMessage());
            return Collections.emptyList();
        }
    }

    /**
     * 取某 model 最大的 proc_version（无任何配置 → null）。
     * <p>实现：用 BaseMapper.selectObjs 查 DISTINCT proc_version，再排序取最大。
     */
    @SuppressWarnings("unchecked")
    public Integer maxProcVersion(String modelId) {
        if (isBlank(modelId)) return null;
        try {
            // PR #5 BUG FIX: 用显式 @Select 方法替代 MyBatis-Plus selectObjs，避免类型映射错误返回 null。
            Integer result = mapper.maxProcVersionByModelId(modelId);
            log.debug("[StepSetting] maxProcVersion modelId={} → {}", modelId, result);
            return result;
        } catch (Exception ex) {
            log.warn("[StepSetting] maxProcVersion SQL 异常: modelId={}, err={}",
                    modelId, ex.getMessage());
            return null;
        }
    }

    // ============================================================
    // 写操作（PR #2）
    // ============================================================

    /**
     * 插入草稿（PR #2）。
     * <p>Service 层在调用本方法前必须完成 etag 校验。
     * <p>本方法不做 etag 校验，仅保证"幂等不重复插入"。
     *
     * @return 影响行数：1=插入成功；0=唯一索引冲突（已存在），调用方应转入 update 分支
     */
    public int insertDraft(StepSettingPO po) {
        if (po == null || isBlank(po.getModelId()) || isBlank(po.getStepId())) return 0;
        if (po.getDelFlag() == null) po.setDelFlag(0);
        if (po.getProcVersion() == null) po.setProcVersion(1);
        try {
            int n = mapper.insertDraft(po);
            log.debug("[StepSetting] insertDraft: modelId={}, procVersion={}, stepId={}, rows={}",
                    po.getModelId(), po.getProcVersion(), po.getStepId(), n);
            return n;
        } catch (Exception ex) {
            log.warn("[StepSetting] insertDraft SQL 异常: modelId={}, stepId={}, err={}",
                    po.getModelId(), po.getStepId(), ex.getMessage());
            return 0;
        }
    }

    /**
     * 按主键全量更新（PR #2）。
     * <p>已校验 etag 和版本冻结后的覆盖写入。
     * <p>采用 COALESCE 兜底（mapper 实现），未传入的字段保留原值，避免历史数据被 NULL 覆盖。
     *
     * @return 影响行数：1=成功；0=主键未命中（被并发删除或不存在）
     */
    public int updateById(StepSettingPO po) {
        if (po == null || po.getId() == null) return 0;
        try {
            int n = mapper.updateById(po);
            log.debug("[StepSetting] updateById: id={}, stepId={}, rows={}",
                    po.getId(), po.getStepId(), n);
            return n;
        } catch (Exception ex) {
            log.warn("[StepSetting] updateById SQL 异常: id={}, stepId={}, err={}",
                    po.getId(), po.getStepId(), ex.getMessage());
            return 0;
        }
    }

    /**
     * 【20260806-P1-fix #W2】批量 upsert（一次 SQL）。
     * <p>PG ON CONFLICT (...) DO UPDATE 一次性合并"插入+冲突转更新"，比 N 次独立 SQL 快 1-2 个数量级。
     * <p>前端保存时整个 model 的 step 一组提交非常常见（典型 10-30 条 step）。
     * <p>注意：本方法默认走"全部字段覆盖"语义，与单条 updateById 的 COALESCE 兜底不同。
     * 适用场景：所有 payload 字段都是从前端整对象提交（实际业务），不存在部分更新。
     *
     * @param pos 待写入的 PO 列表（size >= 1）
     * @return 影响行数（INSERT + UPDATE 触发都计入）
     */
    public int batchUpsert(List<StepSettingPO> pos) {
        if (pos == null || pos.isEmpty()) return 0;
        try {
            int n = mapper.batchUpsert(pos);
            log.debug("[StepSetting] batchUpsert: size={}, rows={}", pos.size(), n);
            return n;
        } catch (Exception ex) {
            log.warn("[StepSetting] batchUpsert SQL 异常: size={}, err={}", pos.size(), ex.getMessage());
            return 0;
        }
    }

    /**
     * 软删除（PR #2 暂未暴露给 Controller，预留）。
     */
    public int softDelete(String modelId, Integer procVersion, String stepId) {
        if (isBlank(modelId) || procVersion == null || isBlank(stepId)) return 0;
        try {
            int n = mapper.softDelete(modelId, procVersion, stepId);
            log.debug("[StepSetting] softDelete: modelId={}, procVersion={}, stepId={}, rows={}",
                    modelId, procVersion, stepId, n);
            return n;
        } catch (Exception ex) {
            log.warn("[StepSetting] softDelete SQL 异常: err={}", ex.getMessage());
            return 0;
        }
    }

    /**
     * 物理删除某 model 下所有 step 配置（PR #5：删除模型时由 ModelApplicationService 调用）。
     */
    public int hardDeleteByModelId(String modelId) {
        if (isBlank(modelId)) return 0;
        try {
            int n = mapper.hardDeleteByModelId(modelId);
            log.info("[StepSetting] hardDeleteByModelId: modelId={}, rows={}", modelId, n);
            return n;
        } catch (Exception ex) {
            log.warn("[StepSetting] hardDeleteByModelId SQL 异常: modelId={}, err={}",
                    modelId, ex.getMessage());
            return 0;
        }
    }

    /**
     * 物理删除某 (model, proc_version) 下所有 step（PR #5：publish 失败清理）。
     */
    public int hardDeleteByModelVersion(String modelId, Integer procVersion) {
        if (isBlank(modelId) || procVersion == null) return 0;
        try {
            int n = mapper.hardDeleteByModelVersion(modelId, procVersion);
            log.info("[StepSetting] hardDeleteByModelVersion: modelId={}, procVersion={}, rows={}",
                    modelId, procVersion, n);
            return n;
        } catch (Exception ex) {
            log.warn("[StepSetting] hardDeleteByModelVersion SQL 异常: err={}", ex.getMessage());
            return 0;
        }
    }

    /**
     * PR #5：跨版本复制 step 配置（替代 v3.copyFromVersion）。
     * <p>典型用法：发布流程时把 draft 配置复制到新 proc_version。
     *
     * @param srcModelId      源 modelId
     * @param srcProcVersion  源 procVersion
     * @param targetModelId   目标 modelId
     * @param targetProcVersion 目标 procVersion
     * @param operatorId      操作人 userId
     * @return 实际插入行数（ON CONFLICT DO NOTHING → 可能小于源行数）
     */
    /**
     * PR #5：跨版本复制 step 配置（替代 v3.copyFromVersion）。
     * <p>典型用法：发布流程时把 draft 配置复制到新 proc_version。
     *
     * @param srcModelId      源 modelId
     * @param srcProcVersion  源 procVersion
     * @param targetModelId   目标 modelId
     * @param targetProcVersion 目标 procVersion
     * @param operatorId      操作人 userId
     * @return 实际插入行数（ON CONFLICT DO NOTHING → 可能小于源行数）
     */
    public int copyFromVersion(String srcModelId, Integer srcProcVersion,
                                String targetModelId, Integer targetProcVersion,
                                String operatorId) {
        if (isBlank(srcModelId) || srcProcVersion == null
                || isBlank(targetModelId) || targetProcVersion == null) {
            return 0;
        }
        try {
            int n = mapper.copyFromVersion(srcModelId, srcProcVersion, targetModelId, targetProcVersion,
                    operatorId == null ? "system" : operatorId);
            log.info("[StepSetting] copyFromVersion: src=({},{}), tgt=({},{}), operator={}, rows={}",
                    srcModelId, srcProcVersion, targetModelId, targetProcVersion, operatorId, n);
            return n;
        } catch (Exception ex) {
            log.warn("[StepSetting] copyFromVersion SQL 异常: src=({},{}), tgt=({},{}), err={}",
                    srcModelId, srcProcVersion, targetModelId, targetProcVersion, ex.getMessage());
            return 0;
        }
    }

    // ============================================================
    // 杂项（PR #1 用）
    // ============================================================

    /**
     * 取某 model 下所有未删除 stepId（用于前端"未配置的 step"清单展示）。
     * <p>PR #5 修复：按最大 proc_version 取。
     */
    public List<String> listActiveStepIds(String modelId) {
        if (isBlank(modelId)) return Collections.emptyList();
        try {
            List<String> list = mapper.listActiveStepIds(modelId);
            return list == null ? Collections.emptyList() : list;
        } catch (Exception ex) {
            log.warn("[StepSetting] listActiveStepIds SQL 异常: modelId={}, err={}",
                    modelId, ex.getMessage());
            return Collections.emptyList();
        }
    }

    /**
     * 取 model 维度最近更新时间（用于轮询变更检测）。
     * <p>空集（model 无任何配置）→ 返回 null，前端按 0 处理。
     */
    public LocalDateTime maxUpdateTime(String modelId) {
        if (isBlank(modelId)) return null;
        try {
            return mapper.maxUpdateTimeByModelId(modelId);
        } catch (Exception ex) {
            log.warn("[StepSetting] maxUpdateTime SQL 异常: modelId={}, err={}",
                    modelId, ex.getMessage());
            return null;
        }
    }

    /**
     * 【20260806-Bug-#2 修复】按版本精确隔离的最大更新时间。
     * <p>用于 SSE 推送的 latestUpdatedAt 字段，避免跨版本误推。
     *
     * @param modelId     流程模型 ID
     * @param procVersion 流程版本号（必传，null 时回退到跨版本）
     * @return 该版本最近 step_setting 的 update_time，无数据返回 null
     */
    public LocalDateTime maxUpdateTimeByVersion(String modelId, Integer procVersion) {
        if (isBlank(modelId)) return null;
        if (procVersion == null) {
            // procVersion 缺失时回退到跨版本查询（兜底，避免 NPE）
            log.debug("[StepSetting] maxUpdateTimeByVersion procVersion=null, 回退到跨版本查询");
            return maxUpdateTime(modelId);
        }
        try {
            return mapper.maxUpdateTimeByModelAndVersion(modelId, procVersion);
        } catch (Exception ex) {
            log.warn("[StepSetting] maxUpdateTimeByVersion SQL 异常: modelId={}, procVersion={}, err={}",
                    modelId, procVersion, ex.getMessage());
            return null;
        }
    }

    /**
     * 20260805-P0-fix (#7)：按 (modelId, procVersion) 取所有该版本下的 step 配置（用于 etag 计算）。
     * <p>返回 List&lt;StepSettingPO&gt;（不带 user_config 等大字段，按需调用方自己决定）。
     * <p>为空 → 返回空列表，绝不抛异常。
     */
    public List<StepSettingPO> findByModelAndVersion(String modelId, Integer procVersion) {
        if (isBlank(modelId) || procVersion == null) {
            return Collections.emptyList();
        }
        try {
            List<StepSettingPO> list = mapper.listByModelVersion(modelId, procVersion);
            return list == null ? Collections.emptyList() : list;
        } catch (Exception ex) {
            log.warn("[StepSetting] findByModelAndVersion SQL 异常: modelId={}, procVersion={}, err={}",
                    modelId, procVersion, ex.getMessage());
            return Collections.emptyList();
        }
    }

    // ============================================================
    // 内部 helper
    // ============================================================

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}