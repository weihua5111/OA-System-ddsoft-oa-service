package org.flowengine.admin.domain.model.business.repository;

import org.flowengine.admin.domain.model.business.entity.SysContractCaseProgress;
import org.flowengine.admin.domain.model.business.entity.SysContractDispute;
import org.flowengine.admin.domain.model.business.entity.SysContractEvidence;
import org.flowengine.admin.infrastructure.business.mapper.SysContractDisputeAggRow;

import java.time.LocalDate;
import java.util.List;

/**
 * 合同纠纷域仓储端口（Tab23 纠纷案件）
 *
 * <p>20261106-chenweihua 三组子资源共用同一契约，约定同 {@link SysContractSubRepository}：</p>
 * <ul>
 *   <li><b>读</b>：纠纷按合同ID取全量；证据/进度按纠纷ID取全量（页面按 Tab 展开，数据量级为几十行），不分页。</li>
 *   <li><b>写</b>：整行表单新增/编辑以实体收参；删除纠纷必须级联证据与进度（{@link #deleteDisputeById}）。</li>
 *   <li><b>流水号</b>：dispute_no = LF + yyyyMMdd + 3 位，当天条数由 {@link #countDisputeOfDay} 提供。</li>
 * </ul>
 */
public interface SysContractDisputeRepository {

    // ==================== 纠纷 ====================

    /** 某合同的全部纠纷，按建档时间倒序 */
    List<SysContractDispute> findDisputes(Long contractId);

    SysContractDispute findDisputeById(Long id);

    /** 当天已有的纠纷单数，用于 LF+yyyyMMdd+3位 流水续号 */
    long countDisputeOfDay(LocalDate day);

    void insertDispute(SysContractDispute dispute);

    /** 全列覆盖更新（同子资源族约定：显式 set 每一列，可选项清空也能落库） */
    boolean updateDispute(SysContractDispute dispute);

    /**
     * 删除纠纷并级联逻辑删除其证据与进度。
     *
     * <p>20261106-chenweihua 一张 UPDATE 各带走子表行，等价于 {@code DELETE FROM evidence WHERE dispute_id IN (…)}：
     * 先删子表再删主行，避免进度/证据挂在已被逻辑删除的纠纷下成为孤儿。</p>
     */
    int deleteDisputeById(Long id);

    /** 纠纷统计（total/negotiating/litigating/arbitrating/closed/争议金额合计） */
    SysContractDisputeAggRow.Stats findDisputeStats(Long contractId);

    // ==================== 证据 ====================

    /** 某纠纷的全部证据，按上传日期倒序 */
    List<SysContractEvidence> findEvidences(Long disputeId);

    SysContractEvidence findEvidenceById(Long id);

    void insertEvidence(SysContractEvidence evidence);

    boolean updateEvidence(SysContractEvidence evidence);

    int deleteEvidenceById(Long id);

    // ==================== 进度 ====================

    /** 某纠纷的全部进度，按进度日期正序（时间轴渲染顺序） */
    List<SysContractCaseProgress> findCaseProgresses(Long disputeId);

    SysContractCaseProgress findCaseProgressById(Long id);

    void insertCaseProgress(SysContractCaseProgress progress);

    boolean updateCaseProgress(SysContractCaseProgress progress);

    int deleteCaseProgressById(Long id);
}