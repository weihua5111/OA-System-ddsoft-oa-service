package org.flowengine.community.domain.service.oa;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.domain.model.common.PageResult;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.community.infrastructure.oa.mapper.ContractLogMapper;
import org.flowengine.community.infrastructure.oa.mapper.ContractMgtMapper;
import org.flowengine.community.infrastructure.oa.mapper.ContractPlanMapper;
import org.flowengine.community.infrastructure.oa.mapper.ContractSealMapper;
import org.flowengine.community.infrastructure.oa.persistence.ContractLogPO;
import org.flowengine.community.infrastructure.oa.persistence.ContractMgtPO;
import org.flowengine.community.infrastructure.oa.persistence.ContractPlanPO;
import org.flowengine.community.infrastructure.oa.persistence.ContractSealPO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 合同一期管理服务实现（台账 / 签署终止 / 用印 / 收付计划 / 到期逾期）
 *
 * <p>规则手写 if + ServiceException；查询全部 SQL 层过滤，分页带上限；详情批量组装禁 N+1；零 XML。</p>
 *
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class OaContractMgtServiceImpl implements OaContractMgtService {

    private final ContractMgtMapper contractMapper;
    private final ContractSealMapper sealMapper;
    private final ContractPlanMapper planMapper;
    private final ContractLogMapper logMapper;

    private static final int MAX_PAGE_SIZE = 100;

    // ==================== 台账 ====================

    @Override
    @SuppressWarnings("unchecked")
    public PageResult<Object> findPage(String keyword, String contractType, String status, String partyB, int pageNo, int pageSize) {
        Page<ContractMgtPO> page = new Page<>(pageNo, clampSize(pageSize));
        LambdaQueryWrapper<ContractMgtPO> w = new LambdaQueryWrapper<>();
        w.eq(ContractMgtPO::getDelFlag, "0")
                .and(keyword != null && !keyword.isBlank(), q -> q.like(ContractMgtPO::getContractName, keyword)
                        .or().like(ContractMgtPO::getContractNo, keyword)
                        .or().like(ContractMgtPO::getPartyB, keyword))
                .eq(contractType != null && !contractType.isBlank(), ContractMgtPO::getContractType, contractType)
                .eq(status != null && !status.isBlank(), ContractMgtPO::getStatus, status)
                .like(partyB != null && !partyB.isBlank(), ContractMgtPO::getPartyB, partyB)
                .orderByDesc(ContractMgtPO::getCreateTime);
        IPage<ContractMgtPO> result = contractMapper.selectPage(page, w);
        return OaPageResults.from(result);
    }

    @Override
    public Map<String, Object> findDetail(Long id) {
        ContractMgtPO po = requireContract(id);
        List<ContractSealPO> seals = sealMapper.selectList(new LambdaQueryWrapper<ContractSealPO>()
                .eq(ContractSealPO::getContractId, id)
                .eq(ContractSealPO::getDelFlag, "0")
                .orderByDesc(ContractSealPO::getApplyTime));
        List<ContractPlanPO> plans = planMapper.selectList(new LambdaQueryWrapper<ContractPlanPO>()
                .eq(ContractPlanPO::getContractId, id)
                .eq(ContractPlanPO::getDelFlag, "0")
                .orderByAsc(ContractPlanPO::getPlanDate));
        Map<String, Object> vo = new HashMap<>();
        vo.put("contract", po);
        vo.put("seals", seals);
        vo.put("plans", plans);
        return vo;
    }

    @Override
    @Transactional
    public String create(Map<String, Object> data, String userId) {
        String name = str(data.get("contractName"));
        if (name == null || name.isBlank()) {
            throw new ServiceException("合同名称不能为空");
        }
        BigDecimal amount = toBd(data.get("amount"), BigDecimal.ZERO);
        if (amount.signum() < 0) {
            throw new ServiceException("合同金额不能为负");
        }
        LocalDateTime start = parseDateTime(data.get("startDate"));
        LocalDateTime end = parseDateTime(data.get("endDate"));
        if (start != null && end != null && end.isBefore(start)) {
            throw new ServiceException("结束日期不能早于开始日期");
        }

        ContractMgtPO po = new ContractMgtPO();
        po.setContractNo(genContractNo());
        po.setContractName(name);
        po.setContractType(defaultStr(data.get("contractType"), "1"));
        po.setPaymentType(defaultStr(data.get("paymentType"), "1"));
        po.setPartyA(str(data.get("partyA")));
        po.setPartyB(str(data.get("partyB")));
        po.setAmount(amount);
        po.setSignDate(parseDateTime(data.get("signDate")));
        po.setStartDate(start);
        po.setEndDate(end);
        po.setStatus(defaultStr(data.get("status"), "draft"));
        po.setRemark(str(data.get("remark")));
        po.setAttachmentUrls(str(data.get("attachmentUrls")));
        po.setResponsiblePersons(str(data.get("responsiblePersons")));
        po.setMembers(str(data.get("members")));
        po.setCopyPersons(str(data.get("copyPersons")));
        po.setOurParty(str(data.get("ourParty")));
        po.setCounterpartyContact(str(data.get("counterpartyContact")));
        po.setCounterpartyPhone(str(data.get("counterpartyPhone")));
        po.setCurrency(defaultStr(data.get("currency"), "CNY"));
        po.setPaymentTerms(str(data.get("paymentTerms")));
        po.setDepositAmount(toBd(data.get("depositAmount"), BigDecimal.ZERO));
        po.setWarrantyMonths(toInt(data.get("warrantyMonths"), 0));
        po.setSealStatus("none");
        po.setRiskLevel(defaultStr(data.get("riskLevel"), "low"));
        po.setArchiveStatus("unfiled");
        po.setCreateBy(userId);
        po.setCreateTime(LocalDateTime.now());
        po.setUpdateBy(userId);
        po.setUpdateTime(LocalDateTime.now());
        po.setDelFlag("0");
        contractMapper.insert(po);
        writeLog(po.getId(), "CREATE", "新建合同 " + name, userId);
        return String.valueOf(po.getId());
    }

    @Override
    @Transactional
    public void update(Long id, Map<String, Object> data, String userId) {
        ContractMgtPO po = requireContract(id);
        if (data.containsKey("contractName") && !str(data.get("contractName")).isBlank()) {
            po.setContractName(str(data.get("contractName")));
        }
        if (data.containsKey("contractType")) po.setContractType(str(data.get("contractType")));
        if (data.containsKey("paymentType")) po.setPaymentType(str(data.get("paymentType")));
        if (data.containsKey("partyA")) po.setPartyA(str(data.get("partyA")));
        if (data.containsKey("partyB")) po.setPartyB(str(data.get("partyB")));
        if (data.containsKey("amount")) po.setAmount(toBd(data.get("amount"), po.getAmount()));
        if (data.containsKey("signDate")) po.setSignDate(parseDateTime(data.get("signDate")));
        LocalDateTime start = data.containsKey("startDate") ? parseDateTime(data.get("startDate")) : po.getStartDate();
        LocalDateTime end = data.containsKey("endDate") ? parseDateTime(data.get("endDate")) : po.getEndDate();
        if (start != null && end != null && end.isBefore(start)) {
            throw new ServiceException("结束日期不能早于开始日期");
        }
        if (data.containsKey("startDate")) po.setStartDate(start);
        if (data.containsKey("endDate")) po.setEndDate(end);
        if (data.containsKey("remark")) po.setRemark(str(data.get("remark")));
        if (data.containsKey("attachmentUrls")) po.setAttachmentUrls(str(data.get("attachmentUrls")));
        if (data.containsKey("responsiblePersons")) po.setResponsiblePersons(str(data.get("responsiblePersons")));
        if (data.containsKey("members")) po.setMembers(str(data.get("members")));
        if (data.containsKey("copyPersons")) po.setCopyPersons(str(data.get("copyPersons")));
        if (data.containsKey("ourParty")) po.setOurParty(str(data.get("ourParty")));
        if (data.containsKey("counterpartyContact")) po.setCounterpartyContact(str(data.get("counterpartyContact")));
        if (data.containsKey("counterpartyPhone")) po.setCounterpartyPhone(str(data.get("counterpartyPhone")));
        if (data.containsKey("currency")) po.setCurrency(str(data.get("currency")));
        if (data.containsKey("paymentTerms")) po.setPaymentTerms(str(data.get("paymentTerms")));
        if (data.containsKey("depositAmount")) po.setDepositAmount(toBd(data.get("depositAmount"), po.getDepositAmount()));
        if (data.containsKey("warrantyMonths")) po.setWarrantyMonths(toInt(data.get("warrantyMonths"), po.getWarrantyMonths()));
        if (data.containsKey("riskLevel")) po.setRiskLevel(str(data.get("riskLevel")));
        if (data.containsKey("archiveStatus")) po.setArchiveStatus(str(data.get("archiveStatus")));
        po.setUpdateBy(userId);
        po.setUpdateTime(LocalDateTime.now());
        contractMapper.updateById(po);
        writeLog(id, "UPDATE", "编辑合同", userId);
    }

    @Override
    @Transactional
    public void delete(Long id, String userId) {
        ContractMgtPO po = requireContract(id);
        po.setDelFlag("1");
        po.setUpdateBy(userId);
        po.setUpdateTime(LocalDateTime.now());
        contractMapper.updateById(po);
        writeLog(id, "DELETE", "删除合同", userId);
    }

    // ==================== 签署 / 状态流转 ====================

    @Override
    @Transactional
    public void sign(Long id, String userId) {
        ContractMgtPO po = requireContract(id);
        if (!"draft".equals(po.getStatus()) && !"pending".equals(po.getStatus())) {
            throw new ServiceException("仅草稿/待签署合同可登记签署，当前状态：" + po.getStatus());
        }
        po.setStatus("signed");
        po.setSignDate(po.getSignDate() != null ? po.getSignDate() : LocalDateTime.now());
        po.setUpdateBy(userId);
        po.setUpdateTime(LocalDateTime.now());
        contractMapper.updateById(po);
        writeLog(id, "SIGN", "完成签署登记", userId);
    }

    @Override
    @Transactional
    public void activate(Long id, String userId) {
        ContractMgtPO po = requireContract(id);
        if (!"signed".equals(po.getStatus())) {
            throw new ServiceException("仅已签署合同可开启履约，当前状态：" + po.getStatus());
        }
        po.setStatus("performing");
        po.setUpdateBy(userId);
        po.setUpdateTime(LocalDateTime.now());
        contractMapper.updateById(po);
        writeLog(id, "ACTIVATE", "开启履约", userId);
    }

    @Override
    @Transactional
    public void terminate(Long id, String reason, String userId) {
        ContractMgtPO po = requireContract(id);
        if ("terminated".equals(po.getStatus()) || "expired".equals(po.getStatus()) || "voided".equals(po.getStatus())) {
            throw new ServiceException("当前状态不可终止：" + po.getStatus());
        }
        po.setStatus("terminated");
        po.setUpdateBy(userId);
        po.setUpdateTime(LocalDateTime.now());
        contractMapper.updateById(po);
        writeLog(id, "TERMINATE", "终止合同，原因：" + (reason == null ? "" : reason), userId);
    }

    // ==================== 用印 ====================

    @Override
    @SuppressWarnings("unchecked")
    public List<Object> sealList(Long contractId) {
        return (List<Object>) (List<?>) sealMapper.selectList(new LambdaQueryWrapper<ContractSealPO>()
                .eq(ContractSealPO::getContractId, contractId)
                .eq(ContractSealPO::getDelFlag, "0")
                .orderByDesc(ContractSealPO::getApplyTime));
    }

    @Override
    @Transactional
    public String sealApply(Map<String, Object> data, String userId) {
        Long contractId = toLong(data.get("contractId"));
        if (contractId == null) throw new ServiceException("缺少合同ID");
        requireContract(contractId);
        String sealType = str(data.get("sealType"));
        if (sealType == null || sealType.isBlank()) throw new ServiceException("请选择印章类型");
        Integer copies = toInt(data.get("copies"), 1);
        if (copies == null || copies < 1) throw new ServiceException("用印份数至少为1");

        ContractSealPO seal = new ContractSealPO();
        seal.setContractId(contractId);
        seal.setSealType(sealType);
        seal.setSealName(str(data.get("sealName")));
        seal.setCopies(copies);
        seal.setPurpose(str(data.get("purpose")));
        seal.setApplicant(userId);
        seal.setApplicantName(str(data.get("applicantName")));
        seal.setCustodian(str(data.get("custodian")));
        seal.setCustodianName(str(data.get("custodianName")));
        seal.setApplyTime(LocalDateTime.now());
        seal.setScenePhotoUrl(str(data.get("scenePhotoUrl")));
        seal.setStatus("pending");
        seal.setRemark(str(data.get("remark")));
        seal.setCreateBy(userId);
        seal.setCreateTime(LocalDateTime.now());
        seal.setUpdateBy(userId);
        seal.setUpdateTime(LocalDateTime.now());
        seal.setDelFlag("0");
        sealMapper.insert(seal);

        ContractMgtPO po = requireContract(contractId);
        po.setSealStatus("applied");
        po.setUpdateBy(userId);
        po.setUpdateTime(LocalDateTime.now());
        contractMapper.updateById(po);
        writeLog(contractId, "SEAL_APPLY", "申请用印 " + sealType + "，份数 " + copies, userId);
        return String.valueOf(seal.getId());
    }

    @Override
    @Transactional
    public void sealDone(Long sealId, String userId) {
        ContractSealPO seal = sealMapper.selectById(sealId);
        if (seal == null || !"0".equals(seal.getDelFlag())) throw new ServiceException("用印记录不存在");
        if (!"pending".equals(seal.getStatus())) throw new ServiceException("仅待用印记录可登记盖章");
        seal.setStatus("sealed");
        seal.setSealTime(LocalDateTime.now());
        seal.setUpdateBy(userId);
        seal.setUpdateTime(LocalDateTime.now());
        sealMapper.updateById(seal);

        ContractMgtPO po = requireContract(seal.getContractId());
        po.setSealStatus("sealed");
        po.setUpdateBy(userId);
        po.setUpdateTime(LocalDateTime.now());
        contractMapper.updateById(po);
        writeLog(seal.getContractId(), "SEAL_DONE", "登记盖章", userId);
    }

    @Override
    @Transactional
    public void sealDelete(Long sealId, String userId) {
        ContractSealPO seal = sealMapper.selectById(sealId);
        if (seal == null || !"0".equals(seal.getDelFlag())) throw new ServiceException("用印记录不存在");
        if (!"pending".equals(seal.getStatus())) throw new ServiceException("仅待用印申请可撤销");
        seal.setDelFlag("1");
        seal.setUpdateBy(userId);
        seal.setUpdateTime(LocalDateTime.now());
        sealMapper.updateById(seal);
        writeLog(seal.getContractId(), "SEAL_DELETE", "撤销用印申请", userId);
    }

    // ==================== 收付计划 ====================

    @Override
    @SuppressWarnings("unchecked")
    public List<Object> planList(Long contractId) {
        return (List<Object>) (List<?>) planMapper.selectList(new LambdaQueryWrapper<ContractPlanPO>()
                .eq(ContractPlanPO::getContractId, contractId)
                .eq(ContractPlanPO::getDelFlag, "0")
                .orderByAsc(ContractPlanPO::getPlanDate));
    }

    @Override
    @Transactional
    public String planCreate(Map<String, Object> data, String userId) {
        Long contractId = toLong(data.get("contractId"));
        if (contractId == null) throw new ServiceException("缺少合同ID");
        requireContract(contractId);
        String planType = str(data.get("planType"));
        if (!"receive".equals(planType) && !"pay".equals(planType)) throw new ServiceException("计划类型应为 receive 或 pay");
        LocalDateTime planDate = parseDateTime(data.get("planDate"));
        if (planDate == null) throw new ServiceException("计划日期不能为空");
        BigDecimal planAmount = toBd(data.get("planAmount"), null);
        if (planAmount == null || planAmount.signum() <= 0) throw new ServiceException("计划金额必须大于0");

        ContractPlanPO plan = new ContractPlanPO();
        plan.setContractId(contractId);
        plan.setPlanDate(planDate);
        plan.setPlanAmount(planAmount);
        plan.setActualAmount(BigDecimal.ZERO);
        plan.setPlanType(planType);
        plan.setStatus("pending");
        plan.setRemark(str(data.get("remark")));
        plan.setCreateBy(userId);
        plan.setCreateTime(LocalDateTime.now());
        plan.setUpdateBy(userId);
        plan.setUpdateTime(LocalDateTime.now());
        plan.setDelFlag("0");
        planMapper.insert(plan);
        return String.valueOf(plan.getId());
    }

    @Override
    @Transactional
    public void planUpdate(Long planId, Map<String, Object> data, String userId) {
        ContractPlanPO plan = requirePlan(planId);
        if (!"pending".equals(plan.getStatus())) throw new ServiceException("仅未结清计划可修改");
        if (data.containsKey("planDate")) plan.setPlanDate(parseDateTime(data.get("planDate")));
        if (data.containsKey("planAmount")) plan.setPlanAmount(toBd(data.get("planAmount"), plan.getPlanAmount()));
        if (data.containsKey("planType")) plan.setPlanType(str(data.get("planType")));
        if (data.containsKey("remark")) plan.setRemark(str(data.get("remark")));
        plan.setUpdateBy(userId);
        plan.setUpdateTime(LocalDateTime.now());
        planMapper.updateById(plan);
    }

    @Override
    @Transactional
    public void planSettle(Long planId, BigDecimal actualAmount, String userId) {
        ContractPlanPO plan = requirePlan(planId);
        if (actualAmount == null || actualAmount.signum() < 0) throw new ServiceException("实际金额不能为负");
        plan.setActualAmount(actualAmount);
        plan.setStatus("done");
        plan.setUpdateBy(userId);
        plan.setUpdateTime(LocalDateTime.now());
        planMapper.updateById(plan);
    }

    @Override
    @Transactional
    public void planDelete(Long planId, String userId) {
        ContractPlanPO plan = requirePlan(planId);
        if (!"pending".equals(plan.getStatus())) throw new ServiceException("仅未结清计划可删除");
        plan.setDelFlag("1");
        plan.setUpdateBy(userId);
        plan.setUpdateTime(LocalDateTime.now());
        planMapper.updateById(plan);
    }

    // ==================== 到期 / 逾期 ====================

    @Override
    @SuppressWarnings("unchecked")
    public PageResult<Object> expiring(int days, int pageNo, int pageSize) {
        if (days <= 0) days = 30;
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime until = now.plusDays(days);
        Page<ContractMgtPO> page = new Page<>(pageNo, clampSize(pageSize));
        LambdaQueryWrapper<ContractMgtPO> w = new LambdaQueryWrapper<>();
        w.eq(ContractMgtPO::getDelFlag, "0")
                .in(ContractMgtPO::getStatus, List.of("signed", "performing"))
                .isNotNull(ContractMgtPO::getEndDate)
                .ge(ContractMgtPO::getEndDate, now)
                .le(ContractMgtPO::getEndDate, until)
                .orderByAsc(ContractMgtPO::getEndDate);
        return OaPageResults.from(contractMapper.selectPage(page, w));
    }

    @Override
    @SuppressWarnings("unchecked")
    public PageResult<Object> overdue(int pageNo, int pageSize) {
        LocalDateTime now = LocalDateTime.now();
        Page<ContractMgtPO> page = new Page<>(pageNo, clampSize(pageSize));
        LambdaQueryWrapper<ContractMgtPO> w = new LambdaQueryWrapper<>();
        w.eq(ContractMgtPO::getDelFlag, "0")
                .in(ContractMgtPO::getStatus, List.of("signed", "performing"))
                .isNotNull(ContractMgtPO::getEndDate)
                .lt(ContractMgtPO::getEndDate, now)
                .orderByAsc(ContractMgtPO::getEndDate);
        return OaPageResults.from(contractMapper.selectPage(page, w));
    }

    // ==================== 私有工具 ====================

    private ContractMgtPO requireContract(Long id) {
        if (id == null) throw new ServiceException("合同ID不能为空");
        ContractMgtPO po = contractMapper.selectById(id);
        if (po == null || !"0".equals(po.getDelFlag())) throw new ServiceException("合同不存在或已删除");
        return po;
    }

    private ContractPlanPO requirePlan(Long planId) {
        if (planId == null) throw new ServiceException("计划ID不能为空");
        ContractPlanPO plan = planMapper.selectById(planId);
        if (plan == null || !"0".equals(plan.getDelFlag())) throw new ServiceException("计划不存在或已删除");
        return plan;
    }

    private void writeLog(Long contractId, String type, String content, String userId) {
        ContractLogPO log = new ContractLogPO();
        log.setContractId(contractId);
        log.setOperateType(type);
        log.setOperateContent(content);
        log.setOperator(userId);
        log.setOperateTime(LocalDateTime.now());
        log.setDelFlag("0");
        logMapper.insert(log);
    }

    /** 生成 HT+yyyyMMdd+4位流水，如 HT */
    private String genContractNo() {
        String prefix = "HT" + LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd")) + "-";
        ContractMgtPO latest = contractMapper.selectOne(new LambdaQueryWrapper<ContractMgtPO>()
                .likeRight(ContractMgtPO::getContractNo, prefix)
                .orderByDesc(ContractMgtPO::getContractNo)
                .last("LIMIT 1"));
        int seq = 1;
        if (latest != null && latest.getContractNo() != null) {
            String tail = latest.getContractNo().substring(prefix.length());
            try {
                seq = Integer.parseInt(tail) + 1;
            } catch (NumberFormatException ignore) {
                seq = 1;
            }
        }
        return prefix + String.format("%04d", seq);
    }

    private int clampSize(int pageSize) {
        if (pageSize < 1) return 20;
        return Math.min(pageSize, MAX_PAGE_SIZE);
    }

    private static String str(Object o) {
        if (o == null) return null;
        String s = String.valueOf(o).trim();
        return s.isEmpty() ? null : s;
    }

    private static String defaultStr(Object o, String dft) {
        String s = str(o);
        return s == null ? dft : s;
    }

    private static BigDecimal toBd(Object o, BigDecimal dft) {
        if (o == null || String.valueOf(o).trim().isEmpty()) return dft;
        try {
            return new BigDecimal(String.valueOf(o).trim());
        } catch (NumberFormatException e) {
            return dft;
        }
    }

    private static Integer toInt(Object o, Integer dft) {
        if (o == null || String.valueOf(o).trim().isEmpty()) return dft;
        try {
            return Integer.valueOf(String.valueOf(o).trim());
        } catch (NumberFormatException e) {
            return dft;
        }
    }

    private static Long toLong(Object o) {
        if (o == null || String.valueOf(o).trim().isEmpty()) return null;
        try {
            return Long.valueOf(String.valueOf(o).trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static LocalDateTime parseDateTime(Object o) {
        String s = str(o);
        if (s == null) return null;
        if (s.length() <= 10) return LocalDate.parse(s).atStartOfDay();
        return LocalDateTime.parse(s.replace(' ', 'T'));
    }
}
