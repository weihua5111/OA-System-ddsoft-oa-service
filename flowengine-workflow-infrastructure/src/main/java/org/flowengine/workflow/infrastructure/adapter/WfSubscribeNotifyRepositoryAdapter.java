package org.flowengine.workflow.infrastructure.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.subscription.WfSubscribeNotify;
import org.flowengine.workflow.domain.repository.WfSubscribeNotifyRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.WfSubscribeNotifyMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.WfSubscribeNotifyPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 订阅通知仓储适配器实现
 * <p>
 * 通过 {@link WfSubscribeNotifyMapper} 操作 fe_wf_subscribe_notify 表，只做 PO 与领域模型逐字段互转。
 * 迁移前散落在 NotificationApplicationService 里的 LambdaQueryWrapper 条件（userId / delFlag /
 * eventType / readStatus 过滤 + createTime 倒序）逐条下沉到本层，保持口径不变。
 *
 */
@Component
@RequiredArgsConstructor
public class WfSubscribeNotifyRepositoryAdapter implements WfSubscribeNotifyRepository {

    private final WfSubscribeNotifyMapper wfSubscribeNotifyMapper;

    @Override
    public int insert(WfSubscribeNotify notify) {
        return wfSubscribeNotifyMapper.insert(toPO(notify));
    }

    @Override
    public int countUnreadByUserId(String userId) {
        return wfSubscribeNotifyMapper.countUnreadByUserId(userId);
    }

    @Override
    public long countByUserIdAndStatus(String userId, String readStatus) {
        LambdaQueryWrapper<WfSubscribeNotifyPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WfSubscribeNotifyPO::getUserId, userId)
                .eq(WfSubscribeNotifyPO::getDelFlag, 0);
        if (readStatus != null && !readStatus.isBlank()) {
            wrapper.eq(WfSubscribeNotifyPO::getReadStatus, readStatus);
        }
        return wfSubscribeNotifyMapper.selectCount(wrapper);
    }

    @Override
    public List<WfSubscribeNotify> findPageByUserId(String userId, String readStatus, int pageNo, int pageSize) {
        LambdaQueryWrapper<WfSubscribeNotifyPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WfSubscribeNotifyPO::getUserId, userId)
                .eq(WfSubscribeNotifyPO::getDelFlag, 0)
                .orderByDesc(WfSubscribeNotifyPO::getCreateTime);
        if (readStatus != null && !readStatus.isBlank()) {
            wrapper.eq(WfSubscribeNotifyPO::getReadStatus, readStatus);
        }
        Page<WfSubscribeNotifyPO> page = wfSubscribeNotifyMapper.selectPage(new Page<>(pageNo, pageSize), wrapper);
        return toDomainList(page.getRecords());
    }

    @Override
    public List<WfSubscribeNotify> findPageByUserIdAndEventType(String userId, String eventType, String readStatus,
                                                                int pageNo, int pageSize) {
        LambdaQueryWrapper<WfSubscribeNotifyPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WfSubscribeNotifyPO::getUserId, userId)
                .eq(WfSubscribeNotifyPO::getDelFlag, 0)
                .orderByDesc(WfSubscribeNotifyPO::getCreateTime);
        if (eventType != null && !eventType.isBlank()) {
            wrapper.eq(WfSubscribeNotifyPO::getEventType, eventType);
        }
        if (readStatus != null && !readStatus.isBlank()) {
            wrapper.eq(WfSubscribeNotifyPO::getReadStatus, readStatus);
        }
        Page<WfSubscribeNotifyPO> page = wfSubscribeNotifyMapper.selectPage(new Page<>(pageNo, pageSize), wrapper);
        return toDomainList(page.getRecords());
    }

    @Override
    public int markAsRead(String notificationId, String userId) {
        // userId 为归属条件，与 Mapper SQL 的 AND user_id = #{userId} 对应；
        // 不传等于把越权改已读的口子重新打开（SEC-02-03）
        return wfSubscribeNotifyMapper.markAsRead(notificationId, userId);
    }

    @Override
    public int markAllAsReadByUserId(String userId) {
        return wfSubscribeNotifyMapper.markAllAsReadByUserId(userId);
    }

    @Override
    public int deleteById(String notificationId) {
        return wfSubscribeNotifyMapper.deleteById(notificationId);
    }

    /**
     * 7a：等价转发 {@code WfSubscribeNotifyMapper.selectBySubscribeId}。
     * 排序沿用原 SQL（由 Mapper 侧的 order by 决定），本层不再追加条件。
     */
    @Override
    public List<WfSubscribeNotify> findBySubscribeId(String subscribeId) {
        return toDomainList(wfSubscribeNotifyMapper.selectBySubscribeId(subscribeId));
    }

    /**
     * 7a：等价替换 Controller 里
     * {@code eq(notifyId).eq(userId).eq(delFlag,0).last("LIMIT 1")} 的 selectOne 写法。
     * 用 selectCount 而非 selectOne：调用方只关心「存不存在」，不需要把整行拉回来。
     */
    @Override
    public boolean existsByNotifyIdAndUserId(String notifyId, String userId) {
        LambdaQueryWrapper<WfSubscribeNotifyPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WfSubscribeNotifyPO::getNotifyId, notifyId)
                .eq(WfSubscribeNotifyPO::getUserId, userId)
                .eq(WfSubscribeNotifyPO::getDelFlag, 0);
        return wfSubscribeNotifyMapper.selectCount(wrapper) > 0;
    }

    /**
     * PO 列表转领域模型列表。
     */
    private List<WfSubscribeNotify> toDomainList(List<WfSubscribeNotifyPO> poList) {
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }

    /**
     * 持久化模型转领域模型（逐字段手写，禁反射/BeanUtils）。
     */
    private WfSubscribeNotify toDomain(WfSubscribeNotifyPO po) {
        if (po == null) {
            return null;
        }
        return WfSubscribeNotify.builder()
                .id(po.getId())
                .notifyId(po.getNotifyId())
                .subscribeId(po.getSubscribeId())
                .instId(po.getInstId())
                .eventType(po.getEventType())
                .userId(po.getUserId())
                .userName(po.getUserName())
                .title(po.getTitle())
                .content(po.getContent())
                .notifyType(po.getNotifyType())
                .sendStatus(po.getSendStatus())
                .sendTime(po.getSendTime())
                .readStatus(po.getReadStatus())
                .readTime(po.getReadTime())
                .createTime(po.getCreateTime())
                .tenantId(po.getTenantId())
                .delFlag(po.getDelFlag())
                .build();
    }

    /**
     * 领域模型转持久化模型（逐字段手写，禁反射/BeanUtils）。
     */
    private WfSubscribeNotifyPO toPO(WfSubscribeNotify notify) {
        if (notify == null) {
            return null;
        }
        WfSubscribeNotifyPO po = new WfSubscribeNotifyPO();
        po.setId(notify.getId());
        po.setNotifyId(notify.getNotifyId());
        po.setSubscribeId(notify.getSubscribeId());
        po.setInstId(notify.getInstId());
        po.setEventType(notify.getEventType());
        po.setUserId(notify.getUserId());
        po.setUserName(notify.getUserName());
        po.setTitle(notify.getTitle());
        po.setContent(notify.getContent());
        po.setNotifyType(notify.getNotifyType());
        po.setSendStatus(notify.getSendStatus());
        po.setSendTime(notify.getSendTime());
        po.setReadStatus(notify.getReadStatus());
        po.setReadTime(notify.getReadTime());
        po.setCreateTime(notify.getCreateTime());
        po.setTenantId(notify.getTenantId());
        po.setDelFlag(notify.getDelFlag());
        return po;
    }

    // ==================== AD-002 第五批新增（ProcessInstancePurgeService 注入端口化，薄委托） ====================

    /** {@inheritDoc} 单参原样转交，返回值不做加工。 */
    @Override
    public int deleteByInstId(String instId) {
        return wfSubscribeNotifyMapper.deleteByInstId(instId);
    }
}
