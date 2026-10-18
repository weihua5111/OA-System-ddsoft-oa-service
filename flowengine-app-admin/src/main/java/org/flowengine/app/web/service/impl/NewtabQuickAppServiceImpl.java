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
 * 20260515-陈伟华-快捷应用业务逻辑实现
 *
 * @author 陈伟华
 * @date 2026-05-15
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NewtabQuickAppServiceImpl extends ServiceImpl<NewtabQuickAppMapper, NewtabQuickApp>
        implements INewtabQuickAppService {

    private final NewtabAppMapper appMapper;

    @Override
    public List<NewtabQuickAppVo> listByCurrentUser(String source) {
        // 20260515-陈伟华-获取当前用户ID
        Long userId = LoginHelper.getUserId();
        
        // 20260515-陈伟华-设置默认值
        if (source == null || source.isEmpty()) {
            source = "pc";
        }

        // 20260515-陈伟华-查询快捷应用列表，按排序号升序
        LambdaQueryWrapper<NewtabQuickApp> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(NewtabQuickApp::getUserId, userId)
                .eq(NewtabQuickApp::getSource, source)
                .orderByAsc(NewtabQuickApp::getSortNo);

        List<NewtabQuickApp> quickApps = baseMapper.selectList(wrapper);
        if (CollUtil.isEmpty(quickApps)) {
            return new ArrayList<>();
        }

        // 20260515-陈伟华-关联应用详细信息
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
        // 20260515-陈伟华-获取当前用户ID
        Long userId = LoginHelper.getUserId();
        
        // 20260515-陈伟华-设置默认值
        if (source == null || source.isEmpty()) {
            source = "pc";
        }

        // 20260515-陈伟华-删除旧数据
        LambdaQueryWrapper<NewtabQuickApp> deleteWrapper = new LambdaQueryWrapper<>();
        deleteWrapper.eq(NewtabQuickApp::getUserId, userId)
                .eq(NewtabQuickApp::getSource, source);
        baseMapper.delete(deleteWrapper);

        // 20260515-陈伟华-批量插入新数据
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
        // 20260515-陈伟华-获取当前用户ID
        Long userId = LoginHelper.getUserId();
        
        // 20260515-陈伟华-设置默认值
        String source = bo.getSource();
        if (source == null || source.isEmpty()) {
            source = "pc";
        }

        // 20260515-陈伟华-检查是否已存在
        LambdaQueryWrapper<NewtabQuickApp> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(NewtabQuickApp::getUserId, userId)
                .eq(NewtabQuickApp::getAppId, bo.getAppId())
                .eq(NewtabQuickApp::getSource, source);

        Long count = baseMapper.selectCount(wrapper);
        if (count > 0) {
            log.warn("快捷应用已存在: userId={}, appId={}, source={}", userId, bo.getAppId(), source);
            return false;
        }

        // 20260515-陈伟华-获取当前最大排序号
        LambdaQueryWrapper<NewtabQuickApp> maxSortWrapper = new LambdaQueryWrapper<>();
        maxSortWrapper.eq(NewtabQuickApp::getUserId, userId)
                .eq(NewtabQuickApp::getSource, source)
                .orderByDesc(NewtabQuickApp::getSortNo)
                .last("LIMIT 1");

        NewtabQuickApp maxSortApp = baseMapper.selectOne(maxSortWrapper);
        int nextSortNo = maxSortApp != null ? maxSortApp.getSortNo() + 1 : 0;

        // 20260515-陈伟华-插入新记录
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
        // 20260515-陈伟华-批量更新排序号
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
