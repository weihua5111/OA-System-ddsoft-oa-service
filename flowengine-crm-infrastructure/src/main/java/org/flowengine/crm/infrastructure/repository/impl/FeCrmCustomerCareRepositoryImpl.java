package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmCustomerCare;
import org.flowengine.crm.domain.enums.CustomerCareStatusEnum;
import org.flowengine.crm.domain.enums.CustomerCareTypeEnum;
import org.flowengine.crm.domain.query.CustomerCareQuery;
import org.flowengine.crm.domain.repository.FeCrmCustomerCareRepository;
import org.flowengine.crm.infrastructure.mapper.FeCrmCustomerCareMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmCustomerCarePO;
import org.flowengine.crm.infrastructure.persistence.converter.FeCrmCustomerCareConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 20261026-chenweihua
 * 客户关怀仓储实现。
 *
 * <p>零 XML、零裸 SQL：全部条件用 LambdaQueryWrapper 拼装，字段名由方法引用推导。
 *
 * <p><b>「已过期」是查询期算出来的状态，库里没有这一列值</b>：
 * 生日列存的是出生年月日，年份与今年不同，无法用日期区间比较，
 * 只能取出生日的月与日两个分量来比（EXTRACT 的两个参数都是占位符绑定，不拼字符串）。
 * 库里存的是「未处理」，查「已过期」时翻译成「未处理 且 生日类型 且 生日落在本月且已过生日」。
 */
@RequiredArgsConstructor
@Repository
public class FeCrmCustomerCareRepositoryImpl implements FeCrmCustomerCareRepository {

    private final FeCrmCustomerCareMapper mapper;

    /** 逻辑删除标记：0 有效 / 1 已删除 */
    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    /** 列表查询的行数上限：/list 是给下拉框用的，不加上限会把整表拉进内存 */
    private static final int LIST_LIMIT = 1000;

    @Override
    public FeCrmCustomerCare selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeCrmCustomerCarePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmCustomerCarePO::getId, id)
                .eq(FeCrmCustomerCarePO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeCrmCustomerCareConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FeCrmCustomerCare> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FeCrmCustomerCarePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(FeCrmCustomerCarePO::getId, ids)
                .eq(FeCrmCustomerCarePO::getDelFlag, NOT_DELETED);
        Map<Long, FeCrmCustomerCare> byId = new LinkedHashMap<>();
        for (FeCrmCustomerCarePO po : mapper.selectList(wrapper)) {
            byId.put(po.getId(), FeCrmCustomerCareConverter.toDomain(po));
        }
        List<FeCrmCustomerCare> ordered = new ArrayList<>(ids.size());
        for (Long id : ids) {
            FeCrmCustomerCare entity = byId.get(id);
            if (entity != null) {
                ordered.add(entity);
            }
        }
        return ordered;
    }

    @Override
    public PageResult<FeCrmCustomerCare> selectPage(int pageNum, int pageSize, CustomerCareQuery query) {
        LambdaQueryWrapper<FeCrmCustomerCarePO> wrapper = buildWrapper(query);
        Page<FeCrmCustomerCarePO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeCrmCustomerCareConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeCrmCustomerCare> selectList(CustomerCareQuery query) {
        LambdaQueryWrapper<FeCrmCustomerCarePO> wrapper = buildWrapper(query);
        wrapper.last("LIMIT " + LIST_LIMIT);
        return mapper.selectList(wrapper).stream()
                .map(FeCrmCustomerCareConverter::toDomain)
                .toList();
    }

    @Override
    public Long insert(FeCrmCustomerCare entity) {
        FeCrmCustomerCarePO po = FeCrmCustomerCareConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FeCrmCustomerCare entity) {
        return mapper.updateById(FeCrmCustomerCareConverter.toPO(entity));
    }

    @Override
    public int updateBatch(List<FeCrmCustomerCare> entities) {
        if (entities == null || entities.isEmpty()) {
            return 0;
        }
        List<FeCrmCustomerCarePO> poList = entities.stream()
                .map(FeCrmCustomerCareConverter::toPO)
                .toList();
        return mapper.updateById(poList).stream()
                .mapToInt(result -> result.getUpdateCounts() == null ? 0 : Arrays.stream(result.getUpdateCounts()).sum())
                .sum();
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeCrmCustomerCarePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeCrmCustomerCarePO::getId, id)
                .eq(FeCrmCustomerCarePO::getDelFlag, NOT_DELETED)
                .set(FeCrmCustomerCarePO::getDelFlag, DELETED)
                .set(FeCrmCustomerCarePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    /** 查询条件拼装：日期区间落在生日上 */
    private LambdaQueryWrapper<FeCrmCustomerCarePO> buildWrapper(CustomerCareQuery query) {
        LambdaQueryWrapper<FeCrmCustomerCarePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmCustomerCarePO::getDelFlag, NOT_DELETED);
        if (query == null) {
            return wrapper.orderByAsc(FeCrmCustomerCarePO::getBirthday).orderByAsc(FeCrmCustomerCarePO::getId);
        }
        wrapper.eq(query.getOwnerId() != null, FeCrmCustomerCarePO::getOwnerId, query.getOwnerId())
                .eq(query.getDeptId() != null, FeCrmCustomerCarePO::getDeptId, query.getDeptId())
                .eq(query.getCustomerId() != null, FeCrmCustomerCarePO::getCustomerId, query.getCustomerId())
                .eq(query.getContactId() != null, FeCrmCustomerCarePO::getContactId, query.getContactId())
                .eq(StringUtils.isNotBlank(query.getCareType()),
                        FeCrmCustomerCarePO::getCareType, query.getCareType())
                .eq(StringUtils.isNotBlank(query.getSendChannel()),
                        FeCrmCustomerCarePO::getSendChannel, query.getSendChannel())
                .eq(StringUtils.isNotBlank(query.getSendStatus()),
                        FeCrmCustomerCarePO::getSendStatus, query.getSendStatus())
                .ge(query.getDateStart() != null, FeCrmCustomerCarePO::getBirthday, query.getDateStart())
                .le(query.getDateEnd() != null, FeCrmCustomerCarePO::getBirthday, query.getDateEnd())
                .and(StringUtils.isNotBlank(query.getKeyword()), w -> w.like(FeCrmCustomerCarePO::getCustomerName, query.getKeyword())
                        .or().like(FeCrmCustomerCarePO::getContactName, query.getKeyword()));
        applyStatusScope(wrapper, query.getStatus());
        return wrapper.orderByAsc(FeCrmCustomerCarePO::getBirthday).orderByAsc(FeCrmCustomerCarePO::getId);
    }

    /**
     * 处理状态过滤。
     * 20261026-chenweihua：「已过期」不是一个库里的状态值，是查询期按生日算出来的，
     * 所以这里要把它翻译成「未处理 且 生日类型 且 生日落在本月且已过生日」；
     * 反过来筛「未处理」时必须把过期候选排除掉，
     * 否则同一条记录会同时出现在「未处理」和「已过期」两个页签里，两个页签的数量也永远对不上。
     */
    private void applyStatusScope(LambdaQueryWrapper<FeCrmCustomerCarePO> wrapper, String status) {
        if (StringUtils.isBlank(status)) {
            return;
        }
        LocalDate today = LocalDate.now();
        if (CustomerCareStatusEnum.EXPIRED.getCode().equals(status)) {
            wrapper.eq(FeCrmCustomerCarePO::getCareType, CustomerCareTypeEnum.BIRTHDAY.getCode())
                    .eq(FeCrmCustomerCarePO::getStatus, CustomerCareStatusEnum.UNHANDLED.getCode())
                    .isNotNull(FeCrmCustomerCarePO::getBirthday)
                    .apply("EXTRACT(MONTH FROM birthday) = {0}", today.getMonthValue())
                    .apply("EXTRACT(DAY FROM birthday) <= {0}", today.getDayOfMonth());
            return;
        }
        if (CustomerCareStatusEnum.UNHANDLED.getCode().equals(status)) {
            wrapper.eq(FeCrmCustomerCarePO::getStatus, CustomerCareStatusEnum.UNHANDLED.getCode());
            wrapper.and(w -> w.ne(FeCrmCustomerCarePO::getCareType, CustomerCareTypeEnum.BIRTHDAY.getCode())
                    .or().isNull(FeCrmCustomerCarePO::getBirthday)
                    .or().apply("EXTRACT(MONTH FROM birthday) <> {0}", today.getMonthValue())
                    .or().apply("EXTRACT(DAY FROM birthday) > {0}", today.getDayOfMonth()));
            return;
        }
        wrapper.eq(FeCrmCustomerCarePO::getStatus, status);
    }
}
