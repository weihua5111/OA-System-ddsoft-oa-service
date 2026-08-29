package org.flowengine.system.service.impl;

import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.MapstructUtils;
import org.flowengine.common.mybatis.core.page.PageQuery;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.system.domain.SysServicePageConfig;
import org.flowengine.system.domain.bo.SysServicePageConfigBo;
import org.flowengine.system.domain.vo.SysServicePageConfigVo;
import org.flowengine.system.mapper.SysServicePageConfigMapper;
import org.flowengine.system.service.ISysServicePageConfigService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 服务页配置服务实现。
 *
 * <p>精简版：保存即生效，不区分草稿/发布/版本。</p>
 */
@RequiredArgsConstructor
@Service
public class SysServicePageConfigServiceImpl implements ISysServicePageConfigService {

    private final SysServicePageConfigMapper configMapper;

    @Override
    public TableDataInfo<SysServicePageConfigVo> selectPageList(SysServicePageConfigBo bo, PageQuery pageQuery) {
        LambdaQueryWrapper<SysServicePageConfig> lqw = buildWrapper(bo);
        Page<SysServicePageConfigVo> page = configMapper.selectVoPage(pageQuery.build(), lqw);
        return TableDataInfo.build(page);
    }

    @Override
    public SysServicePageConfigVo selectById(String id) {
        return configMapper.selectVoById(id);
    }

    @Override
    public SysServicePageConfigVo selectByPageKey(String pageKey) {
        return configMapper.selectVoOne(Wrappers.<SysServicePageConfig>lambdaQuery()
            .eq(SysServicePageConfig::getPageKey, pageKey));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String saveConfig(SysServicePageConfigBo bo) {
        SysServicePageConfig config = MapstructUtils.convert(bo, SysServicePageConfig.class);
        SysServicePageConfig existed = selectEntityByPageKey(bo.getPageKey());
        LocalDateTime now = LocalDateTime.now();

        // 该模块可能在没有登录上下文的大厅配置场景调用，显式补充时间，避免自动填充器跳过。
        config.setUpdateTime(now);
        if (ObjectUtil.isNull(existed)) {
            config.setCreateTime(now);
            configMapper.insert(config);
        } else {
            config.setId(existed.getId());
            config.setCreateTime(existed.getCreateTime());
            configMapper.updateById(config);
        }
        return config.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteById(String id) {
        configMapper.deleteById(id);
    }

    // ==================== 私有方法 ====================

    private LambdaQueryWrapper<SysServicePageConfig> buildWrapper(SysServicePageConfigBo bo) {
        LambdaQueryWrapper<SysServicePageConfig> lqw = Wrappers.lambdaQuery();
        lqw.like(ObjectUtil.isNotNull(bo.getPageKey()) && !bo.getPageKey().isBlank(),
            SysServicePageConfig::getPageKey, bo.getPageKey());
        lqw.like(ObjectUtil.isNotNull(bo.getPageName()) && !bo.getPageName().isBlank(),
            SysServicePageConfig::getPageName, bo.getPageName());
        // updateTime 为空的历史数据按雪花主键倒序兜底，保证最新创建的配置始终位于列表最上方。
        lqw.orderByDesc(SysServicePageConfig::getUpdateTime)
            .orderByDesc(SysServicePageConfig::getId);
        return lqw;
    }

    private SysServicePageConfig selectEntityByPageKey(String pageKey) {
        return configMapper.selectOne(Wrappers.<SysServicePageConfig>lambdaQuery()
            .eq(SysServicePageConfig::getPageKey, pageKey));
    }
}
