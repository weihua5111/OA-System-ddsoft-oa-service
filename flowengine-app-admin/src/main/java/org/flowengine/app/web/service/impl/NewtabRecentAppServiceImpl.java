package org.flowengine.app.web.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.app.web.domain.entity.NewtabApp;
import org.flowengine.app.web.domain.entity.NewtabRecentApp;
import org.flowengine.app.web.domain.vo.NewtabRecentAppVo;
import org.flowengine.app.web.mapper.NewtabAppMapper;
import org.flowengine.app.web.mapper.NewtabRecentAppMapper;
import org.flowengine.app.web.service.INewtabRecentAppService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 最近使用应用Service实现
 * 20260515-陈伟华-最近使用应用业务逻辑实现
 *
 * @author 陈伟华
 * @date 2026-05-15
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NewtabRecentAppServiceImpl extends ServiceImpl<NewtabRecentAppMapper, NewtabRecentApp>
        implements INewtabRecentAppService {

    private final NewtabAppMapper appMapper;

    @Override
    public List<NewtabRecentAppVo> listRecent(String source, Integer limit) {
        // 20260515-陈伟华-获取当前用户ID
        Long userId = LoginHelper.getUserId();
        
        // 20260515-陈伟华-设置默认值
        if (source == null || source.isEmpty()) {
            source = "pc";
        }
        if (limit == null || limit <= 0) {
            limit = 20;
        }
        // R3-033：补上界夹紧，避免超大 limit 拉全表最近记录
        limit = Math.min(limit, 100);

        // 20260515-陈伟华-查询最近使用记录，按最后使用时间倒序
        LambdaQueryWrapper<NewtabRecentApp> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(NewtabRecentApp::getUserId, userId)
                .eq(NewtabRecentApp::getSource, source)
                .orderByDesc(NewtabRecentApp::getLastUseTime)
                .last("LIMIT " + limit);

        List<NewtabRecentApp> recentApps = baseMapper.selectList(wrapper);
        if (CollUtil.isEmpty(recentApps)) {
            return new ArrayList<>();
        }

        // 20260515-陈伟华-关联应用详细信息
        List<NewtabRecentAppVo> result = new ArrayList<>();
        for (NewtabRecentApp recentApp : recentApps) {
            NewtabApp app = appMapper.selectById(recentApp.getAppId());
            if (app != null && app.getStatus() == 1) {
                NewtabRecentAppVo vo = new NewtabRecentAppVo();
                vo.setId(recentApp.getId());
                vo.setAppId(app.getId());
                vo.setAppName(app.getName());
                vo.setAppUrl(app.getUrl());
                vo.setAppIcon(app.getIcon());
                vo.setUseCount(recentApp.getUseCount());
                vo.setLastUseTime(recentApp.getLastUseTime());
                vo.setSource(recentApp.getSource());
                result.add(vo);
            }
        }

        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean recordUse(Long appId, String source) {
        // 20260515-陈伟华-获取当前用户ID
        Long userId = LoginHelper.getUserId();
        
        // 20260515-陈伟华-设置默认值
        if (source == null || source.isEmpty()) {
            source = "pc";
        }

        // 20260515-陈伟华-查询是否已存在记录
        LambdaQueryWrapper<NewtabRecentApp> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(NewtabRecentApp::getUserId, userId)
                .eq(NewtabRecentApp::getAppId, appId)
                .eq(NewtabRecentApp::getSource, source);

        NewtabRecentApp existingRecord = baseMapper.selectOne(wrapper);

        if (existingRecord != null) {
            // 20260515-陈伟华-更新使用次数和最后使用时间
            existingRecord.setUseCount(existingRecord.getUseCount() + 1);
            existingRecord.setLastUseTime(LocalDateTime.now());
            return baseMapper.updateById(existingRecord) > 0;
        } else {
            // 20260515-陈伟华-插入新记录
            NewtabRecentApp newRecord = new NewtabRecentApp();
            newRecord.setAppId(appId);
            newRecord.setUserId(userId);
            newRecord.setUseCount(1);
            newRecord.setLastUseTime(LocalDateTime.now());
            newRecord.setSource(source);
            return baseMapper.insert(newRecord) > 0;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean clear(String source) {
        // 20260515-陈伟华-获取当前用户ID
        Long userId = LoginHelper.getUserId();
        
        // 20260515-陈伟华-设置默认值
        if (source == null || source.isEmpty()) {
            source = "pc";
        }

        // 20260515-陈伟华-删除当前用户的最近使用记录
        LambdaQueryWrapper<NewtabRecentApp> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(NewtabRecentApp::getUserId, userId)
                .eq(NewtabRecentApp::getSource, source);

        return baseMapper.delete(wrapper) >= 0;
    }
}
