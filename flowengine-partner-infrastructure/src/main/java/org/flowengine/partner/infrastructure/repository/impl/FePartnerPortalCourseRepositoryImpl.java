package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPortalCourse;
import org.flowengine.partner.domain.repository.FePartnerPortalCourseRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerPortalCoursePO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerPortalCourseConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerPortalCourseMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 门户课程目录仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：只读 catalog，list 无筛选参数；selectAlive 按 code 升序供闸门统计。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerPortalCourseRepositoryImpl implements FePartnerPortalCourseRepository {

    private final FePartnerPortalCourseMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerPortalCoursePO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("code", FePartnerPortalCoursePO::getCode),
            Map.entry("category", FePartnerPortalCoursePO::getCategory),
            Map.entry("createTime", FePartnerPortalCoursePO::getCreateTime)
    );

    @Override
    public PageResult<FePartnerPortalCourse> selectPage(int pageNum, int pageSize) {
        LambdaQueryWrapper<FePartnerPortalCoursePO> wrapper = new LambdaQueryWrapper<FePartnerPortalCoursePO>()
                .eq(FePartnerPortalCoursePO::getDelFlag, NOT_DELETED);
        PartnerSortSupport.apply(wrapper, null, null, SORT_WHITELIST,
                FePartnerPortalCoursePO::getId, FePartnerPortalCoursePO::getCreateTime);
        Page<FePartnerPortalCoursePO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerPortalCourseConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerPortalCourse selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerPortalCoursePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerPortalCoursePO::getId, id)
                .eq(FePartnerPortalCoursePO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerPortalCourseConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public FePartnerPortalCourse selectByCode(String code) {
        if (code == null || code.isBlank()) {
            return null;
        }
        LambdaQueryWrapper<FePartnerPortalCoursePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerPortalCoursePO::getCode, code)
                .eq(FePartnerPortalCoursePO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerPortalCourseConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FePartnerPortalCourse> selectAlive() {
        LambdaQueryWrapper<FePartnerPortalCoursePO> wrapper = new LambdaQueryWrapper<FePartnerPortalCoursePO>()
                .eq(FePartnerPortalCoursePO::getDelFlag, NOT_DELETED)
                .orderByAsc(FePartnerPortalCoursePO::getCode);
        return mapper.selectList(wrapper).stream().map(FePartnerPortalCourseConverter::toDomain).toList();
    }

    @Override
    public Long insert(FePartnerPortalCourse entity) {
        FePartnerPortalCoursePO po = FePartnerPortalCourseConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerPortalCourse entity) {
        return mapper.updateById(FePartnerPortalCourseConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerPortalCoursePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerPortalCoursePO::getId, ids)
                .eq(FePartnerPortalCoursePO::getDelFlag, NOT_DELETED)
                .set(FePartnerPortalCoursePO::getDelFlag, DELETED)
                .set(FePartnerPortalCoursePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}
