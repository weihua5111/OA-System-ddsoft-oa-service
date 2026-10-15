package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.subscription.InstSubscribe;
import org.flowengine.workflow.domain.repository.InstSubscribeRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstSubscribeMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstSubscribePO;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 流程实例订阅仓储适配器（DDD Infrastructure 层）
 * <p>
 * 通过 {@link InstSubscribeMapper} 操作 fe_wf_inst_subscribe 表，
 * 只做 PO 与领域模型逐字段互转（手写，禁反射/BeanUtils），自定义 SQL 原样转发。
 * 本类刻意不加 {@code @Primary}：按接口类型注入即可被 Spring 唯一匹配。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class InstSubscribeRepositoryAdapter implements InstSubscribeRepository {

    private final InstSubscribeMapper instSubscribeMapper;

    @Override
    public int existsByUserAndInst(String instId, String userId) {
        return instSubscribeMapper.existsByUserAndInst(instId, userId);
    }

    /**
     * 新增订阅并返回带回填主键的实例：MP ASSIGN_ID 会把主键回填到 PO 上。
     */
    @Override
    public InstSubscribe insert(InstSubscribe subscription) {
        InstSubscribePO po = toPO(subscription);
        instSubscribeMapper.insert(po);
        return toDomain(po);
    }

    @Override
    public int updateExpireTime(String instId, String userId, LocalDateTime expireTime) {
        return instSubscribeMapper.updateExpireTime(instId, userId, expireTime);
    }

    @Override
    public int unsubscribe(String instId, String userId) {
        return instSubscribeMapper.unsubscribe(instId, userId);
    }

    @Override
    public int countByUser(String userId) {
        return instSubscribeMapper.countByUser(userId);
    }

    @Override
    public List<InstSubscribe> selectByUserId(String userId, int offset, int limit) {
        return toDomainList(instSubscribeMapper.selectByUserId(userId, offset, limit));
    }

    @Override
    public List<InstSubscribe> selectByInstId(String instId) {
        return toDomainList(instSubscribeMapper.selectByInstId(instId));
    }

    @Override
    public int deleteExpired(LocalDateTime now) {
        return instSubscribeMapper.deleteExpired(now);
    }

    /**
     * 20261015-P1-7a：等价转发 MyBatis-Plus BaseMapper.selectById。
     * 注意此处**不过滤 del_flag** —— 与原 Controller 行为一致，
     * 「是否已软删除」由应用层拿到对象后自行判断。
     */
    @Override
    public InstSubscribe findById(Long id) {
        return toDomain(instSubscribeMapper.selectById(id));
    }

    /**
     * 20261015-P1-7a：定向更新 subscribe_type，不动 expire_time/del_flag/inst_id 等列。
     * update_time 由 SQL 侧置为当前时间（CURRENT_TIMESTAMP），避免依赖应用侧时钟。
     */
    @Override
    public int updateSubscribeType(Long id, String subscribeType) {
        return instSubscribeMapper.update(null,
                new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<InstSubscribePO>()
                        .eq(InstSubscribePO::getId, id)
                        .set(InstSubscribePO::getSubscribeType, subscribeType)
                        .set(InstSubscribePO::getUpdateTime, LocalDateTime.now()));
    }

    private List<InstSubscribe> toDomainList(List<InstSubscribePO> poList) {
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(InstSubscribeRepositoryAdapter::toDomain)
                .collect(Collectors.toList());
    }

    private static InstSubscribe toDomain(InstSubscribePO po) {
        if (po == null) {
            return null;
        }
        InstSubscribe subscribe = new InstSubscribe();
        subscribe.setId(po.getId());
        subscribe.setInstId(po.getInstId());
        subscribe.setUserId(po.getUserId());
        subscribe.setSubscribeType(po.getSubscribeType());
        subscribe.setSubscribeTime(po.getSubscribeTime());
        subscribe.setExpireTime(po.getExpireTime());
        subscribe.setCreateTime(po.getCreateTime());
        subscribe.setUpdateTime(po.getUpdateTime());
        subscribe.setDelFlag(po.getDelFlag());
        return subscribe;
    }

    private static InstSubscribePO toPO(InstSubscribe subscribe) {
        if (subscribe == null) {
            return null;
        }
        InstSubscribePO po = new InstSubscribePO();
        po.setId(subscribe.getId());
        po.setInstId(subscribe.getInstId());
        po.setUserId(subscribe.getUserId());
        po.setSubscribeType(subscribe.getSubscribeType());
        po.setSubscribeTime(subscribe.getSubscribeTime());
        po.setExpireTime(subscribe.getExpireTime());
        po.setCreateTime(subscribe.getCreateTime());
        po.setUpdateTime(subscribe.getUpdateTime());
        po.setDelFlag(subscribe.getDelFlag());
        return po;
    }
}
