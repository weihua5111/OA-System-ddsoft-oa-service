package org.flowengine.admin.application.business.service;

import org.flowengine.admin.domain.model.business.entity.SysContractCaseProgress;
import org.flowengine.admin.domain.model.business.entity.SysContractDispute;
import org.flowengine.admin.domain.model.business.entity.SysContractEvidence;
import org.flowengine.admin.domain.model.business.repository.SysContractDisputeRepository;
import org.flowengine.admin.domain.model.business.repository.SysContractRepository;
import org.flowengine.admin.infrastructure.business.mapper.SysContractDisputeAggRow;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 合同纠纷应用服务（Tab23 纠纷案件）
 *
 * <p>20261106-chenweihua 与 {@link SysContractSubAppService} 同一分层约定，本类做三件事：</p>
 * <ul>
 *   <li><b>码值翻译</b>：disputeTypeName / caseStatusName / currentStageName / evidenceTypeName
 *       由字典现算，中文映射只在这一处维护。</li>
 *   <li><b>归属校验</b>：纠纷必须挂在一个真实合同上；证据/进度必须挂在真实纠纷上，并反查
 *       contractId 冗余落库（删合同时按冗余列一条 UPDATE 带走，同工单回复列的设计）。</li>
 *   <li><b>派生值</b>：dispute_no = LF + yyyyMMdd + 3 位流水；上传人/操作人取登录态，不采信前端。</li>
 * </ul>
 *
 * <p><b>级联删除</b>：删纠纷会顺带删掉它的证据与进度（一张 UPDATE 各带走子表行），必须放在
 * 同一事务里——拆两次调用的话，半路抛错会留下挂在已删纠纷下的孤儿证据。</p>
 */
@Service
public class SysContractDisputeAppService {

    /** 单号日期段格式：LF20261106001 */
    private static final DateTimeFormatter NO_DATE = DateTimeFormatter.BASIC_ISO_DATE;

    /** 纠纷单号前缀 */
    private static final String DISPUTE_NO_PREFIX = "LF";

    /** 纠纷类型中文名 */
    private static final Map<String, String> DISPUTE_TYPE_NAMES = Map.of(
        "negotiation", "协商", "litigation", "诉讼",
        "arbitration", "仲裁", "mediation", "调解", "other", "其他");

    /** 案件状态中文名 */
    private static final Map<String, String> CASE_STATUS_NAMES = Map.of(
        "negotiating", "协商中", "litigating", "诉讼中",
        "arbitrating", "仲裁中", "closed", "已结案", "withdrawn", "已撤诉");

    /** 当前阶段中文名 */
    private static final Map<String, String> CURRENT_STAGE_NAMES = Map.of(
        "filing", "立案", "hearing", "开庭",
        "judgment", "判决", "execution", "执行", "closed", "结案");

    /** 证据类型中文名 */
    private static final Map<String, String> EVIDENCE_TYPE_NAMES = Map.of(
        "contract", "合同文件", "letter", "往来函件", "invoice", "发票票据",
        "photo", "照片影像", "record", "录音录像", "other", "其他");

    private static final Set<String> DISPUTE_TYPES = DISPUTE_TYPE_NAMES.keySet();
    private static final Set<String> CASE_STATUSES = CASE_STATUS_NAMES.keySet();
    private static final Set<String> CURRENT_STAGES = CURRENT_STAGE_NAMES.keySet();
    private static final Set<String> EVIDENCE_TYPES = EVIDENCE_TYPE_NAMES.keySet();

    private final SysContractDisputeRepository disputeRepository;

    /** 只为 requireContract 校验合同存在，不碰主表写操作 */
    private final SysContractRepository contractRepository;

    public SysContractDisputeAppService(SysContractDisputeRepository disputeRepository,
                                        SysContractRepository contractRepository) {
        this.disputeRepository = disputeRepository;
        this.contractRepository = contractRepository;
    }

    /** 纠纷统计（纠纷卡片六数） */
    public record DisputeStats(long totalCases, long negotiatingCount, long litigatingCount,
                               long arbitratingCount, long closedCount,
                               BigDecimal totalDisputeAmount) {
    }

    // ==================================================================
    // 纠纷
    // ==================================================================

    public List<SysContractDispute> listDisputes(Long contractId) {
        return disputeRepository.findDisputes(contractId).stream()
            .map(this::decorateDispute)
            .toList();
    }

    public SysContractDispute disputeDetail(Long id) {
        return decorateDispute(requireDispute(id));
    }

    /**
     * 保存纠纷：无 id 新增，有 id 整行覆盖；纠纷编号只在新增时生成。
     *
     * <p>流水取「当天已有条数 + 1」，与合同编号同一口径，没有加锁：编号只是给人看的单据号，
     * 不承担幂等键职责，并发撞号可接受。</p>
     */
    public void saveDispute(SysContractDispute dispute) {
        requireContract(dispute.getContractId());
        if (isBlank(dispute.getDisputeReason())) {
            throw new ServiceException("纠纷事由不能为空");
        }
        if (!in(DISPUTE_TYPES, dispute.getDisputeType())) {
            throw new ServiceException("纠纷类型不合法：" + dispute.getDisputeType());
        }
        if (!in(CASE_STATUSES, dispute.getCaseStatus())) {
            throw new ServiceException("案件状态不合法：" + dispute.getCaseStatus());
        }
        if (dispute.getCaseStatus() == null) {
            dispute.setCaseStatus(SysContractDispute.CASE_NEGOTIATING);
        }
        if (dispute.getCurrentStage() != null && !in(CURRENT_STAGES, dispute.getCurrentStage())) {
            throw new ServiceException("当前阶段不合法：" + dispute.getCurrentStage());
        }
        if (dispute.getId() == null) {
            dispute.setDisputeNo(nextDisputeNo());
        }
        saveOrUpdate(dispute.getId(), dispute, disputeRepository::insertDispute,
            disputeRepository::updateDispute);
    }

    /**
     * 删除纠纷并级联删除证据与进度。
     *
     * <p>必须先验证纠纷存在（删不存在的行会让前端以为删成功了）；真正的级联删除在仓储里
     * 一条事务完成，见 {@link SysContractDisputeRepository#deleteDisputeById}。</p>
     */
    @Transactional(rollbackFor = Exception.class)
    public void removeDispute(Long id) {
        requireDispute(id);
        disputeRepository.deleteDisputeById(id);
    }

    /** 纠纷统计：一条 FILTER 扫描出案件全口径 + 争议金额合计 */
    public DisputeStats disputeStats(Long contractId) {
        SysContractDisputeAggRow.Stats s = disputeRepository.findDisputeStats(contractId);
        return new DisputeStats(s.getTotalCases(), s.getNegotiatingCount(), s.getLitigatingCount(),
            s.getArbitratingCount(), s.getClosedCount(), s.getTotalDisputeAmount());
    }

    // ==================================================================
    // 证据
    // ==================================================================

    public List<SysContractEvidence> listEvidences(Long disputeId) {
        return disputeRepository.findEvidences(disputeId).stream()
            .map(this::decorateEvidence)
            .toList();
    }

    public SysContractEvidence evidenceDetail(Long id) {
        return decorateEvidence(requireEvidence(id));
    }

    /**
     * 保存证据：提交人/提交日期取登录态；contractId 从纠纷反查冗余列落库。
     * 文件本体走 {@code POST /system/contract/file/upload}，本接口只登记业务元数据。
     */
    public void saveEvidence(SysContractEvidence evidence) {
        SysContractDispute dispute = requireDispute(evidence.getDisputeId());
        if (isBlank(evidence.getEvidenceName())) {
            throw new ServiceException("证据名称不能为空");
        }
        if (!in(EVIDENCE_TYPES, evidence.getEvidenceType())) {
            throw new ServiceException("证据类型不合法：" + evidence.getEvidenceType());
        }
        if (evidence.getContractId() == null) {
            evidence.setContractId(dispute.getContractId());
        }
        if (evidence.getUploaderId() == null) {
            evidence.setUploaderId(LoginHelper.getUserId());
            evidence.setUploaderName(LoginHelper.getNickName());
            evidence.setUploadDate(LocalDate.now());
        }
        saveOrUpdate(evidence.getId(), evidence, disputeRepository::insertEvidence,
            disputeRepository::updateEvidence);
    }

    public void removeEvidence(Long id) {
        requireEvidence(id);
        disputeRepository.deleteEvidenceById(id);
    }

    // ==================================================================
    // 进度
    // ==================================================================

    public List<SysContractCaseProgress> listCaseProgresses(Long disputeId) {
        return disputeRepository.findCaseProgresses(disputeId);
    }

    public SysContractCaseProgress caseProgressDetail(Long id) {
        return requireCaseProgress(id);
    }

    /** 保存进度：操作人取登录态；contractId 从纠纷反查冗余列落库（同证据）。 */
    public void saveCaseProgress(SysContractCaseProgress progress) {
        SysContractDispute dispute = requireDispute(progress.getDisputeId());
        if (isBlank(progress.getProgressContent())) {
            throw new ServiceException("进度内容不能为空");
        }
        if (progress.getProgressDate() == null) {
            progress.setProgressDate(LocalDate.now());
        }
        if (progress.getContractId() == null) {
            progress.setContractId(dispute.getContractId());
        }
        if (progress.getOperatorId() == null) {
            progress.setOperatorId(LoginHelper.getUserId());
            progress.setOperatorName(LoginHelper.getNickName());
        }
        saveOrUpdate(progress.getId(), progress, disputeRepository::insertCaseProgress,
            disputeRepository::updateCaseProgress);
    }

    public void removeCaseProgress(Long id) {
        requireCaseProgress(id);
        disputeRepository.deleteCaseProgressById(id);
    }

    // ==================================================================
    // 内部工具
    // ==================================================================

    /** 纠纷单号：LF + yyyyMMdd + 3 位流水 */
    private String nextDisputeNo() {
        return DISPUTE_NO_PREFIX + LocalDate.now().format(NO_DATE)
            + String.format("%03d", disputeRepository.countDisputeOfDay(LocalDate.now()) + 1);
    }

    /** 翻译纠纷三码值后返回 */
    private SysContractDispute decorateDispute(SysContractDispute d) {
        d.setDisputeTypeName(dictName(DISPUTE_TYPE_NAMES, d.getDisputeType()));
        d.setCaseStatusName(dictName(CASE_STATUS_NAMES, d.getCaseStatus()));
        d.setCurrentStageName(dictName(CURRENT_STAGE_NAMES, d.getCurrentStage()));
        return d;
    }

    /** 翻译证据类型后返回 */
    private SysContractEvidence decorateEvidence(SysContractEvidence e) {
        e.setEvidenceTypeName(dictName(EVIDENCE_TYPE_NAMES, e.getEvidenceType()));
        return e;
    }

    /** 校验纠纷存在（凭证必须挂真实纠纷，同子资源 requireContract 的口径） */
    private SysContractDispute requireDispute(Long disputeId) {
        if (disputeId == null) {
            throw new ServiceException("缺少纠纷ID");
        }
        SysContractDispute d = disputeRepository.findDisputeById(disputeId);
        if (d == null) {
            throw new ServiceException("纠纷不存在或已删除");
        }
        return d;
    }

    private SysContractEvidence requireEvidence(Long id) {
        if (id == null) {
            throw new ServiceException("缺少证据ID");
        }
        SysContractEvidence e = disputeRepository.findEvidenceById(id);
        if (e == null) {
            throw new ServiceException("证据不存在或已删除");
        }
        return e;
    }

    private SysContractCaseProgress requireCaseProgress(Long id) {
        if (id == null) {
            throw new ServiceException("缺少进度ID");
        }
        SysContractCaseProgress p = disputeRepository.findCaseProgressById(id);
        if (p == null) {
            throw new ServiceException("进度不存在或已删除");
        }
        return p;
    }

    /** 新增走 insert，有 id 走全列覆盖 update（同 {@link SysContractRiskAppService#saveOrUpdate}） */
    private <T> void saveOrUpdate(Long id, T entity,
                                  java.util.function.Consumer<T> inserter,
                                  java.util.function.Predicate<T> updater) {
        if (id == null) {
            inserter.accept(entity);
            return;
        }
        if (!updater.test(entity)) {
            throw new ServiceException("数据不存在或已被他人删除");
        }
    }

    /** 校验纠纷挂靠的合同存在（同 {@link SysContractSubAppService#requireContract} 口径） */
    private void requireContract(Long contractId) {
        if (contractId == null) {
            throw new ServiceException("缺少合同ID");
        }
        if (contractRepository.findById(contractId) == null) {
            throw new ServiceException("合同不存在或已删除");
        }
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    /** 字典翻译：先挡 null，空码值不该让整张列表 500 */
    private static String dictName(Map<String, String> dict, String code) {
        return code == null ? null : dict.getOrDefault(code, code);
    }

    /** 同上：Set.of(...).contains(null) 抛 NPE，状态列可能为空时统一走这里 */
    private static boolean in(Set<String> codes, String code) {
        return code != null && codes.contains(code);
    }
}