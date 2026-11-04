package org.flowengine.admin.infrastructure.business.adapter;

import cn.hutool.core.collection.CollUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.admin.domain.model.business.entity.SysContractFile;
import org.flowengine.admin.domain.model.business.entity.SysContractInfo;
import org.flowengine.admin.domain.model.business.entity.SysContractMember;
import org.flowengine.admin.domain.model.business.entity.SysContractPlan;
import org.flowengine.admin.domain.model.business.query.SysContractQuery;
import org.flowengine.admin.domain.model.business.repository.SysContractRepository;
import org.flowengine.admin.infrastructure.business.mapper.SysContractFileMapper;
import org.flowengine.admin.infrastructure.business.mapper.SysContractInfoMapper;
import org.flowengine.admin.infrastructure.business.mapper.SysContractMemberMapper;
import org.flowengine.admin.infrastructure.business.mapper.SysContractPlanMapper;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Set;

/**
 * 合同仓储实现
 *
 * 20261104-chenweihua
 * 性能约定集中在本类落地：
 * 1. 列表查询排除 content/important/related 三个大文本列，列表页用不到，白搬几十KB/行；
 * 2. 子表一律按合同ID集合一次 IN 查询，不做逐合同查询；
 * 3. 统计口径全部走 SysContractInfoMapper.xml 的单条聚合 SQL，一次往返出一张卡的全部指标。
 */
@Component
@RequiredArgsConstructor
public class SysContractRepositoryAdapter implements SysContractRepository {

    /** 列表页不需要的大文本列，取值见 SysContractInfo 字段注释 */
    private static final Set<String> LIST_EXCLUDED_COLUMNS = Set.of("content", "important", "related");

    /** 分页尺寸上限：前端传多大都不让它把整库拉走 */
    private static final int MAX_PAGE_SIZE = 200;

    /** 不分页取数（导出）的硬上限 */
    private static final int EXPORT_MAX_ROWS = 10000;

    private final SysContractInfoMapper infoMapper;
    private final SysContractMemberMapper memberMapper;
    private final SysContractPlanMapper planMapper;
    private final SysContractFileMapper fileMapper;

    @Override
    public IPage<SysContractInfo> selectContractPage(SysContractQuery query) {
        Page<SysContractInfo> page = new Page<>(safePageNum(query.getPageNum()), safePageSize(query.getPageSize()));
        return infoMapper.selectPage(page, buildListWrapper(query));
    }

    @Override
    public List<SysContractInfo> selectContractList(SysContractQuery query) {
        // 20261104-chenweihua 不分页取数一律带 LIMIT，limit 缺省时也要夹到上限：
        // 原写法只在 limit>0 时才加 LIMIT，而导出请求并不带 limit，等于整库读进内存再写 Excel。
        // 借分页插件下发 LIMIT，searchCount=false 省掉一次 COUNT 往返。
        Integer limit = query == null ? null : query.getLimit();
        int size = Math.min(limit == null || limit <= 0 ? EXPORT_MAX_ROWS : limit, EXPORT_MAX_ROWS);
        Page<SysContractInfo> page = new Page<>(1, size, false);
        return infoMapper.selectPage(page, buildListWrapper(query)).getRecords();
    }

    @Override
    public SysContractInfo findById(Long id) {
        return id == null ? null : infoMapper.selectById(id);
    }

    @Override
    public List<SysContractInfo> findByIds(Collection<Long> ids) {
        if (CollUtil.isEmpty(ids)) {
            return List.of();
        }
        return infoMapper.selectBatchIds(ids);
    }

    @Override
    public List<SysContractInfo> findChildren(Collection<Long> parentIds) {
        if (CollUtil.isEmpty(parentIds)) {
            return List.of();
        }
        return infoMapper.selectList(Wrappers.<SysContractInfo>lambdaQuery()
                .in(SysContractInfo::getParentId, parentIds)
                .orderByAsc(SysContractInfo::getId));
    }

    @Override
    public boolean existsNo(String no, Long excludeId) {
        return infoMapper.exists(Wrappers.<SysContractInfo>lambdaQuery()
                .eq(SysContractInfo::getNo, no)
                .ne(excludeId != null, SysContractInfo::getId, excludeId));
    }

    @Override
    public SysContractInfo findByNo(String no) {
        if (no == null || no.isBlank()) {
            return null;
        }
        // limit 1 而不是 selectOne：历史脏数据里同号可能有多行，selectOne 命中多行会直接抛异常
        List<SysContractInfo> rows = infoMapper.selectList(Wrappers.<SysContractInfo>lambdaQuery()
                .select(SysContractInfo::getId, SysContractInfo::getNo)
                .eq(SysContractInfo::getNo, no)
                .orderByAsc(SysContractInfo::getId)
                .last("limit 1"));
        return rows.isEmpty() ? null : rows.get(0);
    }

    @Override
    public int maxSeqOfDate(String datePart) {
        // 编号格式 HT+yyyyMMdd+4位流水：同前缀下按字符串倒序即为流水最大，只回一列、只取一行
        List<SysContractInfo> rows = infoMapper.selectList(Wrappers.<SysContractInfo>lambdaQuery()
                .select(SysContractInfo::getNo)
                .likeRight(SysContractInfo::getNo, "HT" + datePart)
                .orderByDesc(SysContractInfo::getNo)
                .last("limit 1"));
        if (CollUtil.isEmpty(rows)) {
            return 0;
        }
        String no = rows.get(0).getNo();
        try {
            return Integer.parseInt(no.substring(no.length() - 4));
        } catch (NumberFormatException e) {
            // 历史脏数据（手工建的编号不是4位流水）不参与续号，从 0 重新开始
            return 0;
        }
    }

    @Override
    public void insert(SysContractInfo contract) {
        infoMapper.insert(contract);
    }

    @Override
    public boolean updateById(SysContractInfo contract) {
        return infoMapper.updateById(contract) > 0;
    }

    @Override
    public int deleteContractByIds(Collection<Long> ids) {
        if (CollUtil.isEmpty(ids)) {
            return 0;
        }
        return infoMapper.delete(Wrappers.<SysContractInfo>lambdaQuery().in(SysContractInfo::getId, ids));
    }

    @Override
    public int updateParentIds(Collection<Long> ids, Long parentId) {
        if (CollUtil.isEmpty(ids)) {
            return 0;
        }
        // 一条 UPDATE 改完整批，不逐条 select 再 updateById：置空 parent_id 必须走 set，
        // 且这里只需改父ID，取回整行（含大文本列）再写回纯属浪费一次往返
        return infoMapper.update(null, Wrappers.<SysContractInfo>lambdaUpdate()
                .set(SysContractInfo::getParentId, parentId)
                .in(SysContractInfo::getId, ids));
    }

    @Override
    public List<SysContractMember> findMembers(Collection<Long> contractIds) {
        if (CollUtil.isEmpty(contractIds)) {
            return List.of();
        }
        return memberMapper.selectList(Wrappers.<SysContractMember>lambdaQuery()
                .in(SysContractMember::getContractId, contractIds)
                .orderByAsc(SysContractMember::getId));
    }

    @Override
    public void insertMembers(List<SysContractMember> members) {
        if (CollUtil.isNotEmpty(members)) {
            memberMapper.insertBatch(members);
        }
    }

    @Override
    public int deleteMembersByContractIds(Collection<Long> contractIds) {
        if (CollUtil.isEmpty(contractIds)) {
            return 0;
        }
        return memberMapper.delete(Wrappers.<SysContractMember>lambdaQuery()
                .in(SysContractMember::getContractId, contractIds));
    }

    @Override
    public List<SysContractFile> findFiles(Collection<Long> contractIds) {
        if (CollUtil.isEmpty(contractIds)) {
            return List.of();
        }
        return fileMapper.selectList(Wrappers.<SysContractFile>lambdaQuery()
                .in(SysContractFile::getContractId, contractIds)
                .orderByAsc(SysContractFile::getId));
    }

    @Override
    public void insertFiles(List<SysContractFile> files) {
        if (CollUtil.isNotEmpty(files)) {
            fileMapper.insertBatch(files);
        }
    }

    @Override
    public int deleteFilesByContractIds(Collection<Long> contractIds) {
        if (CollUtil.isEmpty(contractIds)) {
            return 0;
        }
        return fileMapper.delete(Wrappers.<SysContractFile>lambdaQuery()
                .in(SysContractFile::getContractId, contractIds));
    }

    @Override
    public int deleteFileById(Long id) {
        return id == null ? 0 : fileMapper.deleteById(id);
    }

    @Override
    public List<SysContractPlan> findPlans(Collection<Long> contractIds) {
        if (CollUtil.isEmpty(contractIds)) {
            return List.of();
        }
        return planMapper.selectList(Wrappers.<SysContractPlan>lambdaQuery()
                .in(SysContractPlan::getContractId, contractIds)
                .orderByAsc(SysContractPlan::getBatchNo)
                .orderByAsc(SysContractPlan::getId));
    }

    @Override
    public SysContractPlan findPlanById(Long id) {
        return id == null ? null : planMapper.selectById(id);
    }

    @Override
    public void insertPlans(List<SysContractPlan> plans) {
        if (CollUtil.isNotEmpty(plans)) {
            planMapper.insertBatch(plans);
        }
    }

    /**
     * 按主键更新计划的全部业务列。
     *
     * <p>20261104-chenweihua 不能直接用 updateById：MP 默认只更新非空字段，而付款计划的
     * 付款条件、验收标准、结算方式等都是可选项，用户把内容删空保存后前端再查还是旧值——
     * 这类「改不掉」的坑只有在 SQL 里显式写 NULL 才能避开，逐列 set 是代价最小的写法。</p>
     *
     * <p>不动 contract_id（计划不允许跨合同挪），也不补 create_by/update_by：
     * 本实体没有 MP 自动填充，批量插入路径同样不写这几个字段，这里单独填反而制造两套口径。</p>
     */
    @Override
    public boolean updatePlanById(SysContractPlan plan) {
        if (plan == null || plan.getId() == null) {
            return false;
        }
        return planMapper.update(null, Wrappers.<SysContractPlan>lambdaUpdate()
                .eq(SysContractPlan::getId, plan.getId())
                .set(SysContractPlan::getBatchNo, plan.getBatchNo())
                .set(SysContractPlan::getSequenceNo, plan.getSequenceNo())
                .set(SysContractPlan::getRatio, plan.getRatio())
                .set(SysContractPlan::getAmount, plan.getAmount())
                .set(SysContractPlan::getCondition, plan.getCondition())
                .set(SysContractPlan::getPaymentMethod, plan.getPaymentMethod())
                .set(SysContractPlan::getAcceptanceStandard, plan.getAcceptanceStandard())
                .set(SysContractPlan::getSettlementMethod, plan.getSettlementMethod())
                .set(SysContractPlan::getAccountPeriod, plan.getAccountPeriod())
                .set(SysContractPlan::getTaskTime, plan.getTaskTime())
                .set(SysContractPlan::getReminder, plan.getReminder())
                .set(SysContractPlan::getRemarks, plan.getRemarks())
                .set(SysContractPlan::getStatus, plan.getStatus())) > 0;
    }

    @Override
    public int deletePlanById(Long id) {
        return id == null ? 0 : planMapper.deleteById(id);
    }

    @Override
    public int deletePlansByContractIds(Collection<Long> contractIds) {
        if (CollUtil.isEmpty(contractIds)) {
            return 0;
        }
        return planMapper.delete(Wrappers.<SysContractPlan>lambdaQuery()
                .in(SysContractPlan::getContractId, contractIds));
    }

    @Override
    public Dashboard dashboardCounts(Long userId) {
        var row = infoMapper.selectDashboardCounts(userId);
        return row == null
                ? new Dashboard(0, 0, 0, 0, 0, 0)
                : new Dashboard(row.getMyCreate(), row.getCaosong(), row.getCanyu(),
                row.getExpiringSoon(), row.getAtRisk(), row.getArchived());
    }

    @Override
    public List<StatusAmount> statusAmounts() {
        return infoMapper.selectStatusAmounts().stream()
                .map(r -> new StatusAmount(r.getStatus(), r.getContractCount(), nullToZero(r.getAmount())))
                .toList();
    }

    @Override
    public PriceAmount priceAmounts(int quarter) {
        var row = infoMapper.selectPriceAmounts(quarter);
        return row == null
                ? new PriceAmount(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO)
                : new PriceAmount(nullToZero(row.getDaishou()), nullToZero(row.getYishou()),
                nullToZero(row.getYingfu()), nullToZero(row.getYifu()));
    }

    @Override
    public List<MonthCount> monthCounts(int year) {
        return infoMapper.selectMonthCounts(year).stream()
                .map(r -> new MonthCount(r.getMonth(), r.getContractCount()))
                .toList();
    }

    @Override
    public List<PlanStat> planStats(int year) {
        return infoMapper.selectPlanStats(year).stream()
                .map(r -> new PlanStat(r.getPaymentType(), r.getTotal(), r.getPaid(), r.getOverdue(),
                        nullToZero(r.getAmount()), nullToZero(r.getPaidAmount())))
                .toList();
    }

    @Override
    public ContractStat purchaseStats(int year) {
        var row = infoMapper.selectPurchaseStats(year);
        return row == null ? new ContractStat(0, 0) : new ContractStat(row.getTotal(), row.getNormal());
    }

    private LambdaQueryWrapper<SysContractInfo> buildListWrapper(SysContractQuery query) {
        LambdaQueryWrapper<SysContractInfo> wrapper = Wrappers.<SysContractInfo>lambdaQuery()
                .select(SysContractInfo.class, col -> !LIST_EXCLUDED_COLUMNS.contains(col.getColumn()));
        if (query == null) {
            return wrapper.orderByDesc(SysContractInfo::getCreateTime);
        }
        String keyword = query.getKeyword();
        if (keyword != null && !keyword.isBlank()) {
            // 标题/编号/甲方/乙方 四合一模糊：一个括号包住4个 OR，避免与其它条件串成优先级歧义
            wrapper.and(w -> w.like(SysContractInfo::getName, keyword)
                    .or().like(SysContractInfo::getNo, keyword)
                    .or().like(SysContractInfo::getPartyA, keyword)
                    .or().like(SysContractInfo::getPartyB, keyword));
        }
        // 20261104-chenweihua 标题/编号改模糊：列表页这两个输入框是「搜索框」，
        // 用户只记得合同名的几个字、编号只输入 HT2026 前缀，等值匹配必然搜不到，
        // 表现就是「明明有数据却查出一张空表」。口径与下方 partyA/partyB 保持一致。
        // type/status/paymentType 等仍走等值：那些是下拉选项，值来自字典，不存在半截值。
        wrapper.like(notBlank(query.getName()), SysContractInfo::getName, query.getName())
                .like(notBlank(query.getNo()), SysContractInfo::getNo, query.getNo())
                .eq(notBlank(query.getType()), SysContractInfo::getType, query.getType())
                .eq(notBlank(query.getStatus()), SysContractInfo::getStatus, query.getStatus())
                .eq(notBlank(query.getPaymentType()), SysContractInfo::getPaymentType, query.getPaymentType())
                .like(notBlank(query.getPartyA()), SysContractInfo::getPartyA, query.getPartyA())
                .like(notBlank(query.getPartyB()), SysContractInfo::getPartyB, query.getPartyB())
                .eq(notBlank(query.getBelongProject()), SysContractInfo::getBelongProject, query.getBelongProject())
                .eq(query.getPrincipalId() != null, SysContractInfo::getPrincipal, query.getPrincipalId())
                .ge(query.getSignTimeStart() != null, SysContractInfo::getSignTime,
                        query.getSignTimeStart() == null ? null : query.getSignTimeStart().atStartOfDay())
                .le(query.getSignTimeEnd() != null, SysContractInfo::getSignTime,
                        query.getSignTimeEnd() == null ? null : query.getSignTimeEnd().atTime(23, 59, 59))
                .in(CollUtil.isNotEmpty(query.getContractIds()), SysContractInfo::getId, query.getContractIds());

        Long me = query.getCurrentUserId();
        if (me != null && isYes(query.getCreateByMe())) {
            wrapper.apply("create_by = cast({0} as varchar)", me);
        }
        if (me != null && isYes(query.getIsJoin())) {
            // 负责人或成员表里的参与人/抄送人任一即算参与，EXISTS 不放大主表行数
            wrapper.apply("(principal = {0} or exists (select 1 from sys_contract_member m"
                    + " where m.contract_id = sys_contract_info.id and m.del_flag = '0' and m.user_id = {0}))", me);
        }
        return wrapper.orderByDesc(SysContractInfo::getCreateTime);
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }

    private static boolean isYes(String s) {
        return "Y".equalsIgnoreCase(s) || "true".equalsIgnoreCase(s);
    }

    private static int safePageNum(Integer pageNum) {
        return pageNum == null || pageNum < 1 ? 1 : pageNum;
    }

    private static int safePageSize(Integer pageSize) {
        return pageSize == null || pageSize < 1 ? MAX_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
    }

    private static BigDecimal nullToZero(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }
}
