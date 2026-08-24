package org.dromara.system.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.dromara.common.core.domain.R;
import org.flowengine.common.core.exception.ServiceException;
import org.dromara.common.mybatis.core.page.PageQuery;
import org.dromara.common.mybatis.core.page.TableDataInfo;
import org.dromara.common.satoken.utils.LoginHelper;
import org.dromara.system.domain.SysDesignPage;
import org.dromara.system.domain.SysDesignPageVersion;
import org.dromara.system.domain.bo.SysDesignPageBo;
import org.dromara.system.domain.bo.SysDesignPageVersionBo;
import org.dromara.system.domain.vo.SysDesignPageVo;
import org.dromara.system.domain.vo.SysDesignPageVersionVo;
import org.dromara.system.mapper.SysDesignPageMapper;
import org.dromara.system.mapper.SysDesignPageVersionMapper;
import org.dromara.system.service.ISysDesignPageService;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 设计页面服务实现
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SysDesignPageServiceImpl implements ISysDesignPageService {

    private final SysDesignPageMapper pageMapper;
    private final SysDesignPageVersionMapper versionMapper;

    @Override
    public R<SysDesignPageVo> save(SysDesignPageBo bo) {
        SysDesignPage page = BeanUtil.copyProperties(bo, SysDesignPage.class);
        if (ObjectUtil.isNotNull(bo.getId())) {
            pageMapper.updateById(page);
        } else {
            page.setUserId(LoginHelper.getUserId());
            pageMapper.insert(page);
        }
        return R.ok(BeanUtil.copyProperties(page, SysDesignPageVo.class));
    }

    @Override
    public R<SysDesignPageVo> getById(String id) {
        SysDesignPage page = pageMapper.selectById(id);
        if (ObjectUtil.isNull(page)) {
            throw new ServiceException("页面不存在");
        }
        return R.ok(BeanUtil.copyProperties(page, SysDesignPageVo.class));
    }

    @Override
    public R<Void> deleteById(String id) {
        pageMapper.deleteById(id);
        return R.ok();
    }

    @Override
    public R<SysDesignPageVersionVo> saveVersion(SysDesignPageVersionBo bo) {
        SysDesignPageVersion version = BeanUtil.copyProperties(bo, SysDesignPageVersion.class);
        version.setCreateBy(LoginHelper.getUserId());
        versionMapper.insert(version);
        return R.ok(BeanUtil.copyProperties(version, SysDesignPageVersionVo.class));
    }

    @Override
    public List<SysDesignPageVersionVo> getVersionList(String pageId) {
        LambdaQueryWrapper<SysDesignPageVersion> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysDesignPageVersion::getPageId, pageId)
            .orderByDesc(SysDesignPageVersion::getCreateTime);
        List<SysDesignPageVersion> versions = versionMapper.selectList(wrapper);
        return BeanUtil.copyToList(versions, SysDesignPageVersionVo.class);
    }

    @Override
    public R<List<SysDesignPageVersionVo>> getVersionsByPageId(String pageId) {
        return R.ok(getVersionList(pageId));
    }

    @Override
    public R<Void> deleteVersion(String pageId, String versionId) {
        versionMapper.deleteById(versionId);
        return R.ok();
    }

    @Override
    public TableDataInfo<SysDesignPageVo> queryPageList(SysDesignPageBo bo, PageQuery pageQuery) {
        LambdaQueryWrapper<SysDesignPage> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysDesignPage::getUserId, LoginHelper.getUserId())
            .like(ObjectUtil.isNotNull(bo.getName()), SysDesignPage::getName, bo.getName())
            .orderByDesc(SysDesignPage::getCreateTime);
        Page<SysDesignPage> page = pageMapper.selectPage(pageQuery.build(), wrapper);
        List<SysDesignPageVo> voList = BeanUtil.copyToList(page.getRecords(), SysDesignPageVo.class);
        return new TableDataInfo<>(voList, page.getTotal());
    }

    @Override
    public List<SysDesignPageVo> getMyPages() {
        LambdaQueryWrapper<SysDesignPage> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysDesignPage::getUserId, LoginHelper.getUserId())
            .orderByDesc(SysDesignPage::getCreateTime);
        List<SysDesignPage> pages = pageMapper.selectList(wrapper);
        return BeanUtil.copyToList(pages, SysDesignPageVo.class);
    }
}