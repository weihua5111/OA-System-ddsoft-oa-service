package org.flowengine.workflow.infrastructure.workflow.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.workflow.UserStampUsage;
import org.flowengine.workflow.domain.repository.UserStampUsageRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.UserStampUsageMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.UserStampUsagePO;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * 用户印章使用记录仓储适配器（DDD Infrastructure 层）
 * <p>
 * 通过 {@link UserStampUsageMapper} 操作 fe_wf_stamp_usage 表。
 * 写入方向做 PO 与领域模型逐字段互转（手写，禁反射/BeanUtils）；
 * 查询方向 Mapper 出参本就是 {@code List<Map<String, Object>>}，原样透传，不做二次包装。
 * 本类刻意不加 {@code @Primary}：按接口类型注入即可被 Spring 唯一匹配。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class UserStampUsageRepositoryAdapter implements UserStampUsageRepository {

    private final UserStampUsageMapper userStampUsageMapper;

    @Override
    public int insert(UserStampUsage usage) {
        return userStampUsageMapper.insert(toPO(usage));
    }

    @Override
    public List<Map<String, Object>> selectUsageListByUserId(String userId, String businessType,
                                                              int offset, int limit) {
        return passthrough(userStampUsageMapper.selectUsageListByUserId(userId, businessType, offset, limit));
    }

    @Override
    public List<Map<String, Object>> selectByInstance(String businessId, String stepId) {
        return passthrough(userStampUsageMapper.selectByInstance(businessId, stepId));
    }

    @Override
    public List<Map<String, Object>> selectByBusiness(String businessType, String businessId) {
        return passthrough(userStampUsageMapper.selectByBusiness(businessType, businessId));
    }

    @Override
    public List<Map<String, Object>> selectByInstanceAndStep(String businessId, String stepId) {
        return passthrough(userStampUsageMapper.selectByInstanceAndStep(businessId, stepId));
    }

    @Override
    public int deleteById(Long id) {
        return userStampUsageMapper.deleteById(id);
    }

    /**
     * Map 行列表原样透传；仅在 Mapper 返回 null 时兜底为空列表，避免调用方 NPE。
     * 不改键名、不改行结构。
     */
    private static List<Map<String, Object>> passthrough(List<Map<String, Object>> rows) {
        return rows == null ? Collections.emptyList() : rows;
    }

    private static UserStampUsagePO toPO(UserStampUsage usage) {
        if (usage == null) {
            return null;
        }
        UserStampUsagePO po = new UserStampUsagePO();
        po.setId(usage.getId());
        po.setStampId(usage.getStampId());
        po.setBusinessType(usage.getBusinessType());
        po.setBusinessId(usage.getBusinessId());
        po.setUserId(usage.getUserId());
        po.setUseTime(usage.getUseTime());
        po.setCreateTime(usage.getCreateTime());
        po.setDelFlag(usage.getDelFlag());
        return po;
    }
}
