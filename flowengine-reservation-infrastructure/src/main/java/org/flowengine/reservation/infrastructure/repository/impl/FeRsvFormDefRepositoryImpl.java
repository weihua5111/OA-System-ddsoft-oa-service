package org.flowengine.reservation.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.domain.common.PageResult;
import org.flowengine.reservation.domain.entity.FeRsvFormDef;
import org.flowengine.reservation.domain.repository.FeRsvFormDefRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvFormDefMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import org.flowengine.reservation.infrastructure.persistence.converter.FeRsvFormDefConverter;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.reservation.infrastructure.persistence.FeRsvFormDefPO;

/**
 * 表单定义仓储实现。
 * 20261007-chenweihua：显式 del_flag 条件与显式逻辑删除，理由同门户配置仓储。
 */
@RequiredArgsConstructor
@Repository
public class FeRsvFormDefRepositoryImpl implements FeRsvFormDefRepository {

    private final FeRsvFormDefMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public FeRsvFormDef selectByServiceAndType(Long serviceId, String formType) {
        if (serviceId == null || formType == null) {
            return null;
        }
        LambdaQueryWrapper<FeRsvFormDefPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvFormDefPO::getServiceId, serviceId)
                .eq(FeRsvFormDefPO::getFormType, formType)
                .eq(FeRsvFormDefPO::getDelFlag, NOT_DELETED)
                // version 降序：同一服务同类型理论上只有一行当前版本，
                // 但历史数据可能有残留，加排序保证取到的一定是最新那份而不是碰运气
                .orderByDesc(FeRsvFormDefPO::getVersion)
                .last("LIMIT 1");
        return FeRsvFormDefConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FeRsvFormDef> listByServiceId(Long serviceId) {
        if (serviceId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeRsvFormDefPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvFormDefPO::getServiceId, serviceId)
                .eq(FeRsvFormDefPO::getDelFlag, NOT_DELETED)
                // 一个服务一段表单可能有多个版本行并存，只取每种类型的当前版本：
                // 直接 group by + max(version) 再回表在 MyBatis-Plus 里要写两条 SQL 或手写子查询，
                // 这里改用 apply + isExists 子查询，一次查询搞定且意图直白
                .apply("version = (SELECT MAX(f2.version) FROM fe_rsv_form_def f2 "
                        + "WHERE f2.service_id = fe_rsv_form_def.service_id "
                        + "AND f2.form_type = fe_rsv_form_def.form_type "
                        + "AND f2.del_flag = '0')")
                .orderByAsc(FeRsvFormDefPO::getFormType);
        return mapper.selectList(wrapper).stream().map(FeRsvFormDefConverter::toDomain).toList();
    }

    @Override
    public FeRsvFormDef selectVersion(Long serviceId, String formType, Integer version) {
        if (serviceId == null || formType == null || version == null) {
            return null;
        }
        LambdaQueryWrapper<FeRsvFormDefPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvFormDefPO::getServiceId, serviceId)
                .eq(FeRsvFormDefPO::getFormType, formType)
                .eq(FeRsvFormDefPO::getVersion, version)
                .eq(FeRsvFormDefPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeRsvFormDefConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public FeRsvFormDef selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeRsvFormDefPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvFormDefPO::getId, id)
                .eq(FeRsvFormDefPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeRsvFormDefConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public int insert(FeRsvFormDef formDef) {
        return mapper.insert(FeRsvFormDefConverter.toPO(formDef));
    }

    @Override
    public int update(FeRsvFormDef formDef) {
        return mapper.updateById(FeRsvFormDefConverter.toPO(formDef));
    }

    @Override
    public int maxVersion(Long serviceId, String formType) {
        if (serviceId == null || formType == null) {
            return 0;
        }
        return mapper.maxVersion(serviceId, formType);
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeRsvFormDefPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvFormDefPO::getId, id)
                .eq(FeRsvFormDefPO::getDelFlag, NOT_DELETED)
                .set(FeRsvFormDefPO::getDelFlag, DELETED)
                .set(FeRsvFormDefPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(FeRsvFormDefConverter.toPO(null), wrapper);
    }

    @Override
    public PageResult<FeRsvFormDef> selectPage(int pageNum, int pageSize, Long serviceId, String formType, String keyword) {
        LambdaQueryWrapper<FeRsvFormDefPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvFormDefPO::getDelFlag, NOT_DELETED)
                .eq(serviceId != null, FeRsvFormDefPO::getServiceId, serviceId)
                .eq(StringUtils.isNotBlank(formType), FeRsvFormDefPO::getFormType, formType)
                .and(StringUtils.isNotBlank(keyword), w -> w.like(FeRsvFormDefPO::getFormName, keyword)
                        .or().like(FeRsvFormDefPO::getFormType, keyword))
                // 每种类型只取当前版本，与管理端「一份表单一行」的心智一致
                .apply("version = (SELECT MAX(f2.version) FROM fe_rsv_form_def f2 "
                        + "WHERE f2.service_id = fe_rsv_form_def.service_id "
                        + "AND f2.form_type = fe_rsv_form_def.form_type "
                        + "AND f2.del_flag = '0')")
                .orderByAsc(FeRsvFormDefPO::getServiceId)
                .orderByAsc(FeRsvFormDefPO::getFormType);
        Page<FeRsvFormDefPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeRsvFormDefConverter::toDomain).toList(), poPage.getTotal(), pageNum, pageSize);
    }
}
