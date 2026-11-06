package org.flowengine.admin.infrastructure.business.adapter;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.flowengine.admin.domain.model.business.entity.SysContractCaseProgress;
import org.flowengine.admin.domain.model.business.entity.SysContractDispute;
import org.flowengine.admin.domain.model.business.entity.SysContractEvidence;
import org.flowengine.admin.domain.model.business.repository.SysContractDisputeRepository;
import org.flowengine.admin.infrastructure.business.mapper.SysContractCaseProgressMapper;
import org.flowengine.admin.infrastructure.business.mapper.SysContractDisputeAggRow;
import org.flowengine.admin.infrastructure.business.mapper.SysContractDisputeMapper;
import org.flowengine.admin.infrastructure.business.mapper.SysContractEvidenceMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

/**
 * 合同纠纷域仓储适配器
 *
 * <p>20261106-chenweihua 实现约定与 {@link SysContractSubRepositoryAdapter} 完全一致：读走
 * lambdaQuery 按合同/纠纷ID取全量；全列覆盖更新用显式 set（子表的 filePath、description、
 * nextStep 这类可选项用户真的会清空再保存，updateById 会静默忽略 null）；删纠纷在适配器内
 * 级联清理证据与进度两张子表，一条 UPDATE 一笔带走。</p>
 */
@Repository
public class SysContractDisputeRepositoryAdapter implements SysContractDisputeRepository {

    private final SysContractDisputeMapper disputeMapper;
    private final SysContractEvidenceMapper evidenceMapper;
    private final SysContractCaseProgressMapper caseProgressMapper;

    public SysContractDisputeRepositoryAdapter(SysContractDisputeMapper disputeMapper,
                                               SysContractEvidenceMapper evidenceMapper,
                                               SysContractCaseProgressMapper caseProgressMapper) {
        this.disputeMapper = disputeMapper;
        this.evidenceMapper = evidenceMapper;
        this.caseProgressMapper = caseProgressMapper;
    }

    // ==================== 纠纷 ====================

    @Override
    public List<SysContractDispute> findDisputes(Long contractId) {
        return disputeMapper.selectList(Wrappers.<SysContractDispute>lambdaQuery()
            .eq(SysContractDispute::getContractId, contractId)
            .orderByDesc(SysContractDispute::getCreateTime)
            .orderByDesc(SysContractDispute::getId));
    }

    @Override
    public SysContractDispute findDisputeById(Long id) {
        return disputeMapper.selectById(id);
    }

    @Override
    public long countDisputeOfDay(LocalDate day) {
        return disputeMapper.selectCount(Wrappers.<SysContractDispute>lambdaQuery()
            .ge(SysContractDispute::getCreateTime, day.atStartOfDay())
            .lt(SysContractDispute::getCreateTime, day.plusDays(1).atStartOfDay()));
    }

    @Override
    public void insertDispute(SysContractDispute dispute) {
        disputeMapper.insert(dispute);
    }

    @Override
    public boolean updateDispute(SysContractDispute d) {
        return disputeMapper.update(null, Wrappers.<SysContractDispute>lambdaUpdate()
            .eq(SysContractDispute::getId, d.getId())
            .set(SysContractDispute::getContractId, d.getContractId())
            .set(SysContractDispute::getDisputeNo, d.getDisputeNo())
            .set(SysContractDispute::getDisputeType, d.getDisputeType())
            .set(SysContractDispute::getDisputeReason, d.getDisputeReason())
            .set(SysContractDispute::getDisputeAmount, d.getDisputeAmount())
            .set(SysContractDispute::getInvolvedParties, d.getInvolvedParties())
            .set(SysContractDispute::getCaseStatus, d.getCaseStatus())
            .set(SysContractDispute::getCurrentStage, d.getCurrentStage())
            .set(SysContractDispute::getCourtOrArbitration, d.getCourtOrArbitration())
            .set(SysContractDispute::getCaseNumber, d.getCaseNumber())
            .set(SysContractDispute::getFilingDate, d.getFilingDate())
            .set(SysContractDispute::getHearingDate, d.getHearingDate())
            .set(SysContractDispute::getHandlerId, d.getHandlerId())
            .set(SysContractDispute::getHandlerName, d.getHandlerName())
            .set(SysContractDispute::getLawyer, d.getLawyer())
            .set(SysContractDispute::getLawyerFee, d.getLawyerFee())
            .set(SysContractDispute::getRemark, d.getRemark())) > 0;
    }

    @Override
    public int deleteDisputeById(Long id) {
        evidenceMapper.delete(Wrappers.<SysContractEvidence>lambdaQuery()
            .eq(SysContractEvidence::getDisputeId, id));
        caseProgressMapper.delete(Wrappers.<SysContractCaseProgress>lambdaQuery()
            .eq(SysContractCaseProgress::getDisputeId, id));
        return disputeMapper.deleteById(id);
    }

    @Override
    public SysContractDisputeAggRow.Stats findDisputeStats(Long contractId) {
        return disputeMapper.selectDisputeStats(contractId);
    }

    // ==================== 证据 ====================

    @Override
    public List<SysContractEvidence> findEvidences(Long disputeId) {
        return evidenceMapper.selectList(Wrappers.<SysContractEvidence>lambdaQuery()
            .eq(SysContractEvidence::getDisputeId, disputeId)
            .orderByDesc(SysContractEvidence::getUploadDate)
            .orderByDesc(SysContractEvidence::getId));
    }

    @Override
    public SysContractEvidence findEvidenceById(Long id) {
        return evidenceMapper.selectById(id);
    }

    @Override
    public void insertEvidence(SysContractEvidence evidence) {
        evidenceMapper.insert(evidence);
    }

    @Override
    public boolean updateEvidence(SysContractEvidence e) {
        return evidenceMapper.update(null, Wrappers.<SysContractEvidence>lambdaUpdate()
            .eq(SysContractEvidence::getId, e.getId())
            .set(SysContractEvidence::getDisputeId, e.getDisputeId())
            .set(SysContractEvidence::getContractId, e.getContractId())
            .set(SysContractEvidence::getEvidenceName, e.getEvidenceName())
            .set(SysContractEvidence::getEvidenceType, e.getEvidenceType())
            .set(SysContractEvidence::getDescription, e.getDescription())
            .set(SysContractEvidence::getFilePath, e.getFilePath())
            .set(SysContractEvidence::getFileName, e.getFileName())
            .set(SysContractEvidence::getFileSize, e.getFileSize())
            .set(SysContractEvidence::getIsKeyEvidence, e.getIsKeyEvidence())
            .set(SysContractEvidence::getUploaderId, e.getUploaderId())
            .set(SysContractEvidence::getUploaderName, e.getUploaderName())
            .set(SysContractEvidence::getUploadDate, e.getUploadDate())
            .set(SysContractEvidence::getRemark, e.getRemark())) > 0;
    }

    @Override
    public int deleteEvidenceById(Long id) {
        return evidenceMapper.deleteById(id);
    }

    // ==================== 进度 ====================

    @Override
    public List<SysContractCaseProgress> findCaseProgresses(Long disputeId) {
        return caseProgressMapper.selectList(Wrappers.<SysContractCaseProgress>lambdaQuery()
            .eq(SysContractCaseProgress::getDisputeId, disputeId)
            .orderByAsc(SysContractCaseProgress::getProgressDate)
            .orderByAsc(SysContractCaseProgress::getId));
    }

    @Override
    public SysContractCaseProgress findCaseProgressById(Long id) {
        return caseProgressMapper.selectById(id);
    }

    @Override
    public void insertCaseProgress(SysContractCaseProgress progress) {
        caseProgressMapper.insert(progress);
    }

    @Override
    public boolean updateCaseProgress(SysContractCaseProgress p) {
        return caseProgressMapper.update(null, Wrappers.<SysContractCaseProgress>lambdaUpdate()
            .eq(SysContractCaseProgress::getId, p.getId())
            .set(SysContractCaseProgress::getDisputeId, p.getDisputeId())
            .set(SysContractCaseProgress::getContractId, p.getContractId())
            .set(SysContractCaseProgress::getStage, p.getStage())
            .set(SysContractCaseProgress::getProgressDate, p.getProgressDate())
            .set(SysContractCaseProgress::getProgressContent, p.getProgressContent())
            .set(SysContractCaseProgress::getProgressResult, p.getProgressResult())
            .set(SysContractCaseProgress::getNextStep, p.getNextStep())
            .set(SysContractCaseProgress::getOperatorId, p.getOperatorId())
            .set(SysContractCaseProgress::getOperatorName, p.getOperatorName())
            .set(SysContractCaseProgress::getRemark, p.getRemark())) > 0;
    }

    @Override
    public int deleteCaseProgressById(Long id) {
        return caseProgressMapper.deleteById(id);
    }
}