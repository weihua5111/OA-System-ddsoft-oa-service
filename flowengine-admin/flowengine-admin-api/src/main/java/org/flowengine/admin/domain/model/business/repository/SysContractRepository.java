package org.flowengine.admin.domain.model.business.repository;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.admin.domain.model.business.entity.SysContractFile;
import org.flowengine.admin.domain.model.business.entity.SysContractInfo;
import org.flowengine.admin.domain.model.business.entity.SysContractMember;
import org.flowengine.admin.domain.model.business.entity.SysContractPlan;
import org.flowengine.admin.domain.model.business.query.SysContractQuery;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;

/**
 * 合同仓储
 *
 * 20261104-chenweihua 分页返回沿用本仓库既有约定（见 OaMeetingRepository、AssetFlowRepository），
 * 直接暴露 IPage，避免为多一层分页壳再写一次转换。
 *
 * 性能约定：主表与三张子表一律「按合同ID集合批量查、批量写」，
 * 详情聚合与列表聚合都只允许一次 IN 查询，禁止在循环里逐条读写（规范禁 N+1）。
 */
public interface SysContractRepository {

    /** 分页查询（列表页） */
    IPage<SysContractInfo> selectContractPage(SysContractQuery query);

    /** 不分页查询，受 query.limit 上限约束（导出、下拉用） */
    List<SysContractInfo> selectContractList(SysContractQuery query);

    SysContractInfo findById(Long id);

    /** 按ID集合批量取（详情聚合子合同、导出回查用） */
    List<SysContractInfo> findByIds(Collection<Long> ids);

    /** 按父合同ID集合批量取子合同 */
    List<SysContractInfo> findChildren(Collection<Long> parentIds);

    /** 编号是否已占用（排除自身，用于保存前查重） */
    boolean existsNo(String no, Long excludeId);

    /**
     * 按编号取一条未删除的合同（导入时据此判断该行是新增还是更新）。
     *
     * <p>20261104-chenweihua 不复用 existsNo，是因为它只回 boolean，而导入需要主键才能把
     * 「编号已存在」转成更新；编号为空时直接返回 null，不做无意义的库查询。</p>
     */
    SysContractInfo findByNo(String no);

    /** 当天已有编号的最大流水，用于 generateNo 生成 HT+yyyyMMdd+4位流水 */
    int maxSeqOfDate(String datePart);

    void insert(SysContractInfo contract);

    boolean updateById(SysContractInfo contract);

    /** 逻辑删除主表 */
    int deleteContractByIds(Collection<Long> ids);

    /**
     * 批量改父合同ID：parentId 传 null 表示解除关联。
     * 20261104-chenweihua 单独开这个方法，是因为 MyBatis-Plus 的 updateById 会忽略实体里的 null 字段，
     * 用它置空 parent_id 会静默不生效，表现为「子合同取消关联后仍然挂着」。
     */
    int updateParentIds(Collection<Long> ids, Long parentId);

    // ==================== 参与方 ====================

    List<SysContractMember> findMembers(Collection<Long> contractIds);

    void insertMembers(List<SysContractMember> members);

    int deleteMembersByContractIds(Collection<Long> contractIds);

    // ==================== 附件 ====================

    List<SysContractFile> findFiles(Collection<Long> contractIds);

    void insertFiles(List<SysContractFile> files);

    int deleteFilesByContractIds(Collection<Long> contractIds);

    int deleteFileById(Long id);

    // ==================== 收付款计划 ====================

    List<SysContractPlan> findPlans(Collection<Long> contractIds);

    SysContractPlan findPlanById(Long id);

    void insertPlans(List<SysContractPlan> plans);

    boolean updatePlanById(SysContractPlan plan);

    int deletePlanById(Long id);

    int deletePlansByContractIds(Collection<Long> contractIds);

    // ==================== 统计聚合 ====================

    /** 合同首页六张卡片计数：单条聚合 SQL，含 EXISTS 子查询，不走多次往返 */
    Dashboard dashboardCounts(Long userId);

    /** 按状态分组的合同数与金额（列表页状态卡片） */
    List<StatusAmount> statusAmounts();

    /** 指定季度的收付金额（合同首页财务卡） */
    PriceAmount priceAmounts(int quarter);

    /** 指定年度按签约月分组的合同数（合同首页柱状图，缺失月份由调用方补 0） */
    List<MonthCount> monthCounts(int year);

    /** 指定年度按收付类型分组的计划达成情况（健康度指标） */
    List<PlanStat> planStats(int year);

    /** 指定年度采购合同总数与其中正常履约数（采购合同健康度） */
    ContractStat purchaseStats(int year);

    /** 合同首页卡片计数 */
    record Dashboard(long myCreate, long caosong, long canyu, long expiringSoon, long atRisk, long archived) {
    }

    /** 单个状态的合同数与金额合计 */
    record StatusAmount(String status, long contractCount, BigDecimal amount) {
    }

    /** 季度收付金额：待收/已收/应付/已付 */
    record PriceAmount(BigDecimal daishou, BigDecimal yishou, BigDecimal yingfu, BigDecimal yifu) {
    }

    /** 某月合同数 */
    record MonthCount(int month, long contractCount) {
    }

    /**
     * 某收付类型下的计划达成情况
     *
     * @param paymentType 1 收款 2 付款
     * @param total       计划批次数
     * @param paid        已结清批次数
     * @param overdue     到期未结清批次数
     * @param amount      计划金额合计
     * @param paidAmount  已结清金额合计
     */
    record PlanStat(String paymentType, long total, long paid, long overdue, BigDecimal amount, BigDecimal paidAmount) {
    }

    /** 采购合同计数：total 全部，normal 履行中或已完成 */
    record ContractStat(long total, long normal) {
    }
}
