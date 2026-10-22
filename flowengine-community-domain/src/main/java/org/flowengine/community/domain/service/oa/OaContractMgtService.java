package org.flowengine.community.domain.service.oa;

import com.baomidou.mybatisplus.core.metadata.IPage;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 合同一期管理服务接口（台账 CRUD / 签署终止 / 用印登记 / 收付计划 / 到期逾期）
 *
 * <p>一期不接审批流、不做 AI 审查、不重建用户权限；复用现有 sa-token。</p>
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface OaContractMgtService {

    /** 台账分页（SQL 层条件过滤，禁止内存过滤分页） */
    IPage<Object> findPage(String keyword, String contractType, String status, String partyB, int pageNo, int pageSize);

    /** 详情：主表 + 用印记录 + 收付计划，一次性批量组装（禁 N+1） */
    Map<String, Object> findDetail(Long id);

    /** 新建台账，返回主键 id；自动生成编号 HT+yyyyMMdd+4位流水 */
    String create(Map<String, Object> data, String userId);

    /** 增量更新，空值不覆盖 */
    void update(Long id, Map<String, Object> data, String userId);

    /** 逻辑删除 */
    void delete(Long id, String userId);

    /** 登记完成签署：draft/pending -> signed，并写操作日志 */
    void sign(Long id, String userId);

    /** 开启履约：signed -> performing */
    void activate(Long id, String userId);

    /** 终止/解除：-> terminated，记录原因 */
    void terminate(Long id, String reason, String userId);

    // ==================== 用印登记 ====================

    List<Object> sealList(Long contractId);

    String sealApply(Map<String, Object> data, String userId);

    /** 保管人登记盖章：pending -> sealed，回写主表 seal_status=sealed */
    void sealDone(Long sealId, String userId);

    /** 撤销未用印申请 */
    void sealDelete(Long sealId, String userId);

    // ==================== 收付计划 ====================

    List<Object> planList(Long contractId);

    String planCreate(Map<String, Object> data, String userId);

    void planUpdate(Long planId, Map<String, Object> data, String userId);

    /** 登记实际收付，结清 -> done */
    void planSettle(Long planId, BigDecimal actualAmount, String userId);

    void planDelete(Long planId, String userId);

    // ==================== 到期 / 逾期（SQL 过滤 + 分页） ====================

    IPage<Object> expiring(int days, int pageNo, int pageSize);

    IPage<Object> overdue(int pageNo, int pageSize);
}
