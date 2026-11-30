package org.flowengine.app.web.service.impl;

import cn.hutool.core.collection.CollUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.app.web.domain.bo.NewtabQuickAppBo;
import org.flowengine.app.web.domain.entity.NewtabApp;
import org.flowengine.app.web.domain.entity.NewtabQuickApp;
import org.flowengine.app.web.domain.vo.NewtabQuickAppVo;
import org.flowengine.app.web.mapper.NewtabAppMapper;
import org.flowengine.app.web.mapper.NewtabQuickAppMapper;
import org.flowengine.app.web.service.INewtabQuickAppService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * 快捷应用Service实现
 * 快捷应用业务逻辑实现
 *
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NewtabQuickAppServiceImpl extends ServiceImpl<NewtabQuickAppMapper, NewtabQuickApp>
        implements INewtabQuickAppService {

    private final NewtabAppMapper appMapper;

    @Override
    public List<NewtabQuickAppVo> listByCurrentUser(String source) {
        Long userId = LoginHelper.getUserId();
        
        if (source == null || source.isEmpty()) {
            source = "pc";
        }

        LambdaQueryWrapper<NewtabQuickApp> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(NewtabQuickApp::getUserId, userId)
                .eq(NewtabQuickApp::getSource, source)
                .orderByAsc(NewtabQuickApp::getSortNo);

        List<NewtabQuickApp> quickApps = baseMapper.selectList(wrapper);
        if (CollUtil.isEmpty(quickApps)) {
            return new ArrayList<>();
        }

        List<NewtabQuickAppVo> result = new ArrayList<>();
        for (NewtabQuickApp quickApp : quickApps) {
            NewtabApp app = appMapper.selectById(quickApp.getAppId());
            if (app != null && app.getStatus() == 1) {
                NewtabQuickAppVo vo = new NewtabQuickAppVo();
                vo.setId(quickApp.getId());
                vo.setAppId(app.getId());
                vo.setAppName(app.getName());
                vo.setAppUrl(app.getUrl());
                vo.setAppIcon(app.getIcon());
                vo.setSortNo(quickApp.getSortNo());
                vo.setSource(quickApp.getSource());
                result.add(vo);
            }
        }

        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean batchSave(List<NewtabQuickAppBo> list, String source) {
        Long userId = LoginHelper.getUserId();
        
        if (source == null || source.isEmpty()) {
            source = "pc";
        }

        LambdaQueryWrapper<NewtabQuickApp> deleteWrapper = new LambdaQueryWrapper<>();
        deleteWrapper.eq(NewtabQuickApp::getUserId, userId)
                .eq(NewtabQuickApp::getSource, source);
        baseMapper.delete(deleteWrapper);

        if (CollUtil.isNotEmpty(list)) {
            for (int i = 0; i < list.size(); i++) {
                NewtabQuickAppBo bo = list.get(i);
                NewtabQuickApp entity = new NewtabQuickApp();
                entity.setAppId(bo.getAppId());
                entity.setUserId(userId);
                entity.setSortNo(i);
                entity.setSource(source);
                baseMapper.insert(entity);
            }
        }

        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean add(NewtabQuickAppBo bo) {
        Long userId = LoginHelper.getUserId();
        
        String source = bo.getSource();
        if (source == null || source.isEmpty()) {
            source = "pc";
        }

        LambdaQueryWrapper<NewtabQuickApp> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(NewtabQuickApp::getUserId, userId)
                .eq(NewtabQuickApp::getAppId, bo.getAppId())
                .eq(NewtabQuickApp::getSource, source);

        Long count = baseMapper.selectCount(wrapper);
        if (count > 0) {
            log.warn("快捷应用已存在: userId={}, appId={}, source={}", userId, bo.getAppId(), source);
            return false;
        }

        LambdaQueryWrapper<NewtabQuickApp> maxSortWrapper = new LambdaQueryWrapper<>();
        maxSortWrapper.eq(NewtabQuickApp::getUserId, userId)
                .eq(NewtabQuickApp::getSource, source)
                .orderByDesc(NewtabQuickApp::getSortNo)
                .last("LIMIT 1");

        NewtabQuickApp maxSortApp = baseMapper.selectOne(maxSortWrapper);
        int nextSortNo = maxSortApp != null ? maxSortApp.getSortNo() + 1 : 0;

        NewtabQuickApp entity = new NewtabQuickApp();
        entity.setAppId(bo.getAppId());
        entity.setUserId(userId);
        entity.setSortNo(nextSortNo);
        entity.setSource(source);

        return baseMapper.insert(entity) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean delete(Long id) {
        // R2-E 修复：只能删除本人的快捷应用，按登录态 userId 过滤，禁止按 id 直删他人记录
        Long userId = LoginHelper.getUserId();
        LambdaQueryWrapper<NewtabQuickApp> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(NewtabQuickApp::getId, id)
                .eq(NewtabQuickApp::getUserId, userId);
        return baseMapper.delete(wrapper) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateSort(List<NewtabQuickAppBo> list) {
        if (CollUtil.isEmpty(list)) {
            return false;
        }

        // R2-E 修复：只能改本人记录的排序，update 条件强制带 userId，禁止按 id 改他人排序
        Long userId = LoginHelper.getUserId();
        for (int i = 0; i < list.size(); i++) {
            NewtabQuickAppBo bo = list.get(i);
            if (bo.getId() != null) {
                LambdaUpdateWrapper<NewtabQuickApp> wrapper = new LambdaUpdateWrapper<>();
                wrapper.set(NewtabQuickApp::getSortNo, i)
                        .eq(NewtabQuickApp::getId, bo.getId())
                        .eq(NewtabQuickApp::getUserId, userId);
                baseMapper.update(null, wrapper);
            }
        }

        return true;
    }
}
