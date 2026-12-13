package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.subscription.WfSubscribe;
import org.flowengine.workflow.domain.repository.WfSubscribeRepository;
import org.flowengine.workflow.infrastructure.workflow.persistence.WfSubscribePO;
import org.flowengine.workflow.infrastructure.workflow.mapper.WfSubscribeMapper;
import org.springframework.stereotype.Component;

/**
 * {@link WfSubscribeRepository} 的 infrastructure 实现（薄委托）。
 *
 * <p>AD-002 第五批（ProcessInstancePurgeService 注入端口化）新增。
 * 通过 {@link WfSubscribeMapper} 操作 fe_wf_subscribe 表。
 * 与 InstSubscribeRepositoryAdapter（fe_wf_inst_subscribe 表）刻意分立，两张表不可互换。
 */
@Component
@RequiredArgsConstructor
public class WfSubscribeRepositoryAdapter implements WfSubscribeRepository {

    private final WfSubscribeMapper wfSubscribeMapper;

    /** {@inheritDoc} 单参原样转交，返回值不做加工。 */
    @Override
    public int deleteByInstId(String instId) {
        return wfSubscribeMapper.deleteByInstId(instId);
    }
    // ==================== AD-002 第八批新增（TaskNextStep/ProcessAdvanced/Model 注入端口化，薄委托） ====================

    /** {@inheritDoc} 自定义 SQL 原样转交，影响行数不做加工。 */
    @Override
    public int deleteByProcKey(String procKey) {
        return wfSubscribeMapper.deleteByProcKey(procKey);
    }

    // ==================== AD-002 第十三批新增（ProcessOperationService 注入端口化） ====================

    /** {@inheritDoc} 五参原样转交 XML SQL selectByUserAndTarget，未命中返回 null（薄委托不兜底）。 */
    @Override
    public WfSubscribe findByUserAndTarget(String userId, String subscribeType, String procKey,
                                           String instId, String status) {
        return toDomain(wfSubscribeMapper.selectByUserAndTarget(userId, subscribeType, procKey, instId, status));
    }

    /** {@inheritDoc} 领域模型逐字段转 PO 后原样转交 BaseMapper insert，返回行数不加工。 */
    @Override
    public int insert(WfSubscribe subscribe) {
        return wfSubscribeMapper.insert(toPO(subscribe));
    }

    /**
     * PO 转领域模型（手写逐字段，与 {@link #toPO} 严格对称；与 WfSubscribePO 字段集差分=0）。
     */
    private static WfSubscribe toDomain(WfSubscribePO po) {
        if (po == null) {
            return null;
        }
        WfSubscribe domain = new WfSubscribe();
        domain.setId(po.getId());
        domain.setSubscribeId(po.getSubscribeId());
        domain.setSubscribeType(po.getSubscribeType());
        domain.setProcKey(po.getProcKey());
        domain.setProcId(po.getProcId());
        domain.setProcName(po.getProcName());
        domain.setInstId(po.getInstId());
        domain.setUserId(po.getUserId());
        domain.setUserName(po.getUserName());
        domain.setStatus(po.getStatus());
        domain.setNotifyTypes(po.getNotifyTypes());
        domain.setSubscribeTime(po.getSubscribeTime());
        domain.setUnsubscribeTime(po.getUnsubscribeTime());
        domain.setCreateTime(po.getCreateTime());
        domain.setUpdateTime(po.getUpdateTime());
        domain.setTenantId(po.getTenantId());
        domain.setDelFlag(po.getDelFlag());
        return domain;
    }

    /**
     * 领域模型转 PO（手写逐字段，禁反射/BeanUtils）。
     */
    private static WfSubscribePO toPO(WfSubscribe domain) {
        if (domain == null) {
            return null;
        }
        WfSubscribePO po = new WfSubscribePO();
        po.setId(domain.getId());
        po.setSubscribeId(domain.getSubscribeId());
        po.setSubscribeType(domain.getSubscribeType());
        po.setProcKey(domain.getProcKey());
        po.setProcId(domain.getProcId());
        po.setProcName(domain.getProcName());
        po.setInstId(domain.getInstId());
        po.setUserId(domain.getUserId());
        po.setUserName(domain.getUserName());
        po.setStatus(domain.getStatus());
        po.setNotifyTypes(domain.getNotifyTypes());
        po.setSubscribeTime(domain.getSubscribeTime());
        po.setUnsubscribeTime(domain.getUnsubscribeTime());
        po.setCreateTime(domain.getCreateTime());
        po.setUpdateTime(domain.getUpdateTime());
        po.setTenantId(domain.getTenantId());
        po.setDelFlag(domain.getDelFlag());
        return po;
    }
}
