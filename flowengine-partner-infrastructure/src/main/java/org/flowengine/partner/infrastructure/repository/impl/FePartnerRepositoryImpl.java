package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartner;
import org.flowengine.partner.domain.query.FePartnerQuery;
import org.flowengine.partner.domain.repository.FePartnerRepository;
import org.flowengine.partner.infrastructure.mapper.FePartnerMapper;
import org.flowengine.partner.infrastructure.persistence.FePartnerPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerConverter;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 伙伴主档仓储实现。
 * 20261115-chenweihua：显式 del_flag 条件与显式逻辑删除 —— 不加 @TableLogic（契约 00 卷），
 * 逻辑删除后仍需支持运维查询与合并追溯。
 *
 * <p><b>role/grade 筛选用 LIKE 打 text 列</b>：roles 是 JSON 文本，
 * 写入统一经应用层 ObjectMapper 序列化（无空格，键序固定），
 * 故 {@code '%"type":"supplier"%'} 能稳定命中。取值在应用层先过枚举校验，
 * 且 MP 的 like 是参数绑定，拼不进注入。jsonb 包含查询（@>）与「零裸 SQL」红线冲突，不用。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerRepositoryImpl implements FePartnerRepository {

    private final FePartnerMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    /**
     * 可排序字段白名单（契约 01 卷 §1.2）。
     * key 是前端排序面板传的字段名，value 是真实列引用 —— 用列引用而不是列名字符串，
     * 列名写错编译期就报「找不到符号」，且 sort 永远只当 Map 的 key，拼不进 SQL。
     */
    private static final Map<String, SFunction<FePartnerPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("name", FePartnerPO::getName),
            Map.entry("partnerNo", FePartnerPO::getPartnerNo),
            Map.entry("status", FePartnerPO::getStatus),
            Map.entry("annualAmount", FePartnerPO::getAnnualAmount),
            Map.entry("riskScore", FePartnerPO::getRiskScore),
            Map.entry("lastFollowTime", FePartnerPO::getLastFollowTime),
            Map.entry("createTime", FePartnerPO::getCreateTime)
    );

    @Override
    public FePartner selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerPO::getId, id)
                .eq(FePartnerPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<FePartner> selectPage(int pageNum, int pageSize, FePartnerQuery query) {
        LambdaQueryWrapper<FePartnerPO> wrapper = buildWrapper(query);
        PartnerSortSupport.apply(wrapper, query == null ? null : query.getSort(),
                query == null ? null : query.getOrderDirection(), SORT_WHITELIST,
                FePartnerPO::getId, FePartnerPO::getCreateTime);
        Page<FePartnerPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(FePartner entity) {
        FePartnerPO po = FePartnerConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    /**
     * 整行更新：PO 上的 @Version 让全局乐观锁拦截器自动追加
     * {@code WHERE version=原值} 且 {@code SET version=原值+1}。
     * 影响行数 0 = 版本冲突（或记录已被删），由应用层翻译成固定文案。
     */
    @Override
    public int update(FePartner entity) {
        return mapper.updateById(FePartnerConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerPO::getId, ids)
                .eq(FePartnerPO::getDelFlag, NOT_DELETED)
                .set(FePartnerPO::getDelFlag, DELETED)
                .set(FePartnerPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public long countByCreditCode(String creditCode, Long excludeId) {
        if (StringUtils.isBlank(creditCode)) {
            return 0L;
        }
        LambdaQueryWrapper<FePartnerPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerPO::getCreditCode, creditCode)
                .eq(FePartnerPO::getDelFlag, NOT_DELETED)
                .ne(excludeId != null, FePartnerPO::getId, excludeId);
        Long count = mapper.selectCount(wrapper);
        return count == null ? 0L : count;
    }

    @Override
    public List<Long> selectIdsForScope(Long ownerId, Long deptId) {
        LambdaQueryWrapper<FePartnerPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(FePartnerPO::getId)
                .eq(FePartnerPO::getDelFlag, NOT_DELETED)
                .eq(ownerId != null, FePartnerPO::getOwnerId, ownerId)
                .eq(deptId != null, FePartnerPO::getDeptId, deptId);
        return mapper.selectList(wrapper).stream().map(FePartnerPO::getId).toList();
    }

    @Override
    public List<FePartner> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FePartnerPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(FePartnerPO::getId, ids)
                .eq(FePartnerPO::getDelFlag, NOT_DELETED)
                .orderByAsc(FePartnerPO::getCreateTime)
                .orderByAsc(FePartnerPO::getId);
        return mapper.selectList(wrapper).stream().map(FePartnerConverter::toDomain).toList();
    }

    @Override
    public List<FePartner> selectByScope(Long ownerId, Long deptId) {
        LambdaQueryWrapper<FePartnerPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerPO::getDelFlag, NOT_DELETED)
                .eq(ownerId != null, FePartnerPO::getOwnerId, ownerId)
                .eq(deptId != null, FePartnerPO::getDeptId, deptId)
                .orderByAsc(FePartnerPO::getCreateTime)
                .orderByAsc(FePartnerPO::getId);
        return mapper.selectList(wrapper).stream().map(FePartnerConverter::toDomain).toList();
    }

    /**
     * 组装查询条件。
     * 查询条件与 Query 对象一一对应，集中在这一处组装，
     * 分页与后续导出路径复用同一份口径，避免「分页能筛出来、导出筛不出来」。
     */
    private LambdaQueryWrapper<FePartnerPO> buildWrapper(FePartnerQuery query) {
        LambdaQueryWrapper<FePartnerPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerPO::getDelFlag, NOT_DELETED);
        if (query == null) {
            return wrapper;
        }
        wrapper.eq(StringUtils.isNotBlank(query.getStatus()), FePartnerPO::getStatus, query.getStatus())
                .eq(query.getOwnerId() != null, FePartnerPO::getOwnerId, query.getOwnerId())
                .eq(query.getDeptId() != null, FePartnerPO::getDeptId, query.getDeptId())
                // 角色/等级命中 roles JSON 数组里任一元素（写入键序固定，见类注释）
                .like(StringUtils.isNotBlank(query.getRole()), FePartnerPO::getRoles,
                        "\"type\":\"" + query.getRole() + "\"")
                .like(StringUtils.isNotBlank(query.getGrade()), FePartnerPO::getRoles,
                        "\"grade\":\"" + query.getGrade() + "\"")
                .and(StringUtils.isNotBlank(query.getKeyword()), w -> w
                        .like(FePartnerPO::getName, query.getKeyword())
                        .or().like(FePartnerPO::getShortName, query.getKeyword())
                        .or().like(FePartnerPO::getPartnerNo, query.getKeyword())
                        .or().like(FePartnerPO::getCreditCode, query.getKeyword()));
        return wrapper;
    }
}