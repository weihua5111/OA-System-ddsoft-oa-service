package org.flowengine.im.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.im.domain.model.aggregate.ImAutoWelcome;
import org.flowengine.im.domain.model.value.WelcomeTriggerType;
import org.flowengine.im.domain.repository.ImAutoWelcomeRepository;
import org.flowengine.infrastructure.im.mapper.ImAutoWelcomeMapper;
import org.flowengine.infrastructure.im.po.ImAutoWelcomePO;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * ImAutoWelcomeRepositoryImpl - Welcome Message Repository Implementation
 *
 * @author 陈伟华
 */
@Repository
public class ImAutoWelcomeRepositoryImpl implements ImAutoWelcomeRepository {

    private final ImAutoWelcomeMapper welcomeMapper;

    public ImAutoWelcomeRepositoryImpl(ImAutoWelcomeMapper welcomeMapper) {
        this.welcomeMapper = welcomeMapper;
    }

    @Override
    public ImAutoWelcome save(ImAutoWelcome welcome) {
        if (welcome.getWelcomeId() == null) {
            welcome.setWelcomeId(java.util.UUID.randomUUID().toString().replace("-", ""));
        }
        if (welcome.getCreateTime() == null) {
            welcome.setCreateTime(LocalDateTime.now());
        }
        welcome.setDelFlag(0);
        welcomeMapper.insert(toPO(welcome));
        return welcome;
    }

    @Override
    public Optional<ImAutoWelcome> findById(String welcomeId) {
        ImAutoWelcomePO po = welcomeMapper.selectById(welcomeId);
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public List<ImAutoWelcome> findAllEnabled() {
        LambdaQueryWrapper<ImAutoWelcomePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ImAutoWelcomePO::getDelFlag, 0)
               .eq(ImAutoWelcomePO::getIsEnabled, true)
               .orderByDesc(ImAutoWelcomePO::getPriority)
               .orderByDesc(ImAutoWelcomePO::getCreateTime);
        return welcomeMapper.selectList(wrapper).stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public List<ImAutoWelcome> findByTriggerType(String triggerType) {
        LambdaQueryWrapper<ImAutoWelcomePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ImAutoWelcomePO::getDelFlag, 0)
               .eq(ImAutoWelcomePO::getIsEnabled, true)
               .eq(ImAutoWelcomePO::getTriggerType, triggerType)
               .orderByDesc(ImAutoWelcomePO::getPriority)
               .orderByDesc(ImAutoWelcomePO::getCreateTime);
        return welcomeMapper.selectList(wrapper).stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public void deleteById(String welcomeId) {
        ImAutoWelcomePO po = new ImAutoWelcomePO();
        po.setWelcomeId(welcomeId);
        po.setDelFlag(1);
        po.setUpdateTime(LocalDateTime.now());
        welcomeMapper.updateById(po);
    }

    @Override
    public IPage<ImAutoWelcome> pageQuery(Page<ImAutoWelcome> page) {
        LambdaQueryWrapper<ImAutoWelcomePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ImAutoWelcomePO::getDelFlag, 0)
               .orderByDesc(ImAutoWelcomePO::getCreateTime);
        IPage<ImAutoWelcomePO> poPage = welcomeMapper.selectPage(
                new Page<>(page.getCurrent(), page.getSize()), wrapper);
        page.setRecords(poPage.getRecords().stream().map(this::toDomain).toList());
        page.setTotal(poPage.getTotal());
        return page;
    }

    @Override
    public ImAutoWelcome update(ImAutoWelcome welcome) {
        welcome.setUpdateTime(LocalDateTime.now());
        welcomeMapper.updateById(toPO(welcome));
        return welcome;
    }

    private ImAutoWelcome toDomain(ImAutoWelcomePO po) {
        if (po == null) {
            return null;
        }
        ImAutoWelcome welcome = new ImAutoWelcome();
        welcome.setWelcomeId(po.getWelcomeId());
        welcome.setWelcomeName(po.getWelcomeName());
        welcome.setWelcomeType(po.getWelcomeType());
        welcome.setTriggerType(WelcomeTriggerType.fromCode(po.getTriggerType()));
        welcome.setWelcomeContent(po.getWelcomeContent());
        welcome.setWelcomePicture(po.getWelcomePicture());
        welcome.setWelcomeAudio(po.getWelcomeAudio());
        welcome.setIsEnabled(po.getIsEnabled());
        welcome.setPriority(po.getPriority());
        welcome.setCreateBy(po.getCreateBy());
        welcome.setCreateTime(po.getCreateTime());
        welcome.setUpdateBy(po.getUpdateBy());
        welcome.setUpdateTime(po.getUpdateTime());
        welcome.setDelFlag(po.getDelFlag());
        welcome.setRemark(po.getRemark());
        return welcome;
    }

    private ImAutoWelcomePO toPO(ImAutoWelcome welcome) {
        ImAutoWelcomePO po = new ImAutoWelcomePO();
        po.setWelcomeId(welcome.getWelcomeId());
        po.setWelcomeName(welcome.getWelcomeName());
        po.setWelcomeType(welcome.getWelcomeType());
        po.setTriggerType(welcome.getTriggerType() != null ? welcome.getTriggerType().getCode() : null);
        po.setWelcomeContent(welcome.getWelcomeContent());
        po.setWelcomePicture(welcome.getWelcomePicture());
        po.setWelcomeAudio(welcome.getWelcomeAudio());
        po.setIsEnabled(welcome.getIsEnabled());
        po.setPriority(welcome.getPriority());
        po.setCreateBy(welcome.getCreateBy());
        po.setCreateTime(welcome.getCreateTime());
        po.setUpdateBy(welcome.getUpdateBy());
        po.setUpdateTime(welcome.getUpdateTime());
        po.setDelFlag(welcome.getDelFlag());
        po.setRemark(welcome.getRemark());
        return po;
    }
}
