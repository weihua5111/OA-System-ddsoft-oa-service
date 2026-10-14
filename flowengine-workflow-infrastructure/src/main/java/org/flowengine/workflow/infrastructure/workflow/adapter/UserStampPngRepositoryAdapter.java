package org.flowengine.workflow.infrastructure.workflow.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.workflow.UserStampPng;
import org.flowengine.workflow.domain.repository.UserStampPngRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.UserStampPngMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.UserStampPngPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 用户印章图片仓储适配器（DDD Infrastructure 层）
 * <p>
 * 通过 {@link UserStampPngMapper} 操作 fe_wf_user_stamp_png 表，
 * 只做 PO 与领域模型逐字段互转（手写，禁反射/BeanUtils）。
 * 本类刻意不加 {@code @Primary}：按接口类型注入即可被 Spring 唯一匹配。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class UserStampPngRepositoryAdapter implements UserStampPngRepository {

    private final UserStampPngMapper userStampPngMapper;

    @Override
    public List<UserStampPng> selectListByUserId(String userId) {
        return toDomainList(userStampPngMapper.selectListByUserId(userId));
    }

    @Override
    public UserStampPng selectById(Long id) {
        return toDomain(userStampPngMapper.selectById(id));
    }

    @Override
    public UserStampPng selectDefaultByUserId(String userId) {
        return toDomain(userStampPngMapper.selectDefaultByUserId(userId));
    }

    @Override
    public int clearDefaultByUserId(String userId) {
        return userStampPngMapper.clearDefaultByUserId(userId);
    }

    @Override
    public int setDefaultById(Long id) {
        return userStampPngMapper.setDefaultById(id);
    }

    /**
     * 新增印章并返回带回填主键的实例：MP ASSIGN_ID 会把主键回填到 PO 上。
     */
    @Override
    public UserStampPng insert(UserStampPng stamp) {
        UserStampPngPO po = toPO(stamp);
        userStampPngMapper.insert(po);
        return toDomain(po);
    }

    /**
     * 按主键整条更新（MyBatis-Plus updateById(T entity) 语义，仅更新非 null 字段）。
     * 注意：Mapper 上还有一个三参重载 updateById(id, stampName, isDefault)，
     * 此处传单个实体，与迁移前的调用点静态解析到同一方法。
     */
    @Override
    public int updateById(UserStampPng stamp) {
        return userStampPngMapper.updateById(toPO(stamp));
    }

    @Override
    public int deleteByIdAndUserId(Long id, String userId) {
        return userStampPngMapper.deleteByIdAndUserId(id, userId);
    }

    private List<UserStampPng> toDomainList(List<UserStampPngPO> poList) {
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(UserStampPngRepositoryAdapter::toDomain)
                .collect(Collectors.toList());
    }

    private static UserStampPng toDomain(UserStampPngPO po) {
        if (po == null) {
            return null;
        }
        UserStampPng stamp = new UserStampPng();
        stamp.setId(po.getId());
        stamp.setUserId(po.getUserId());
        stamp.setUserName(po.getUserName());
        stamp.setStampName(po.getStampName());
        stamp.setStampUrl(po.getStampUrl());
        stamp.setIsDefault(po.getIsDefault());
        stamp.setCreateTime(po.getCreateTime());
        stamp.setDelFlag(po.getDelFlag());
        return stamp;
    }

    private static UserStampPngPO toPO(UserStampPng stamp) {
        if (stamp == null) {
            return null;
        }
        UserStampPngPO po = new UserStampPngPO();
        po.setId(stamp.getId());
        po.setUserId(stamp.getUserId());
        po.setUserName(stamp.getUserName());
        po.setStampName(stamp.getStampName());
        po.setStampUrl(stamp.getStampUrl());
        po.setIsDefault(stamp.getIsDefault());
        po.setCreateTime(stamp.getCreateTime());
        po.setDelFlag(stamp.getDelFlag());
        return po;
    }
}
