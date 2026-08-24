package org.flowengine.appbusiness.persistence.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.business.domain.repository.BusinessSpecialRepository;
import org.flowengine.appbusiness.persistence.mapper.FeBusinessSpecialMapper;
import org.flowengine.business.domain.po.FeBusinessSpecialPO;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 业务专题仓储实现（Infrastructure 层）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Repository
@RequiredArgsConstructor
public class BusinessSpecialRepositoryImpl implements BusinessSpecialRepository {

    private final FeBusinessSpecialMapper specialMapper;

    @Override
    public IPage<FeBusinessSpecialPO> selectPage(Page<FeBusinessSpecialPO> page, FeBusinessSpecialPO dto) {
        return specialMapper.selectSpecialPage(page, dto);
    }

    @Override
    public FeBusinessSpecialPO selectById(Long id) {
        return specialMapper.selectSpecialById(id);
    }

    @Override
    public FeBusinessSpecialPO selectByCode(String specialCode) {
        return specialMapper.selectSpecialByCode(specialCode);
    }

    @Override
    public IPage<FeBusinessSpecialPO> selectEnabledPage(Page<FeBusinessSpecialPO> page) {
        return specialMapper.selectEnabledSpecialPage(page);
    }

    @Override
    public List<FeBusinessSpecialPO> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return specialMapper.selectList(
            new LambdaQueryWrapper<FeBusinessSpecialPO>()
                .in(FeBusinessSpecialPO::getId, ids)
        );
    }

    @Override
    public List<FeBusinessSpecialPO> selectAllEnabled() {
        return specialMapper.selectList(
            new LambdaQueryWrapper<FeBusinessSpecialPO>()
                .eq(FeBusinessSpecialPO::getEnabled, true)
                .orderByAsc(FeBusinessSpecialPO::getSort)
        );
    }

    @Override
    public void insert(FeBusinessSpecialPO po) {
        specialMapper.insert(po);
    }

    @Override
    public void updateById(FeBusinessSpecialPO po) {
        specialMapper.updateById(po);
    }

    @Override
    public void deleteById(Long id) {
        specialMapper.deleteById(id);
    }
}
