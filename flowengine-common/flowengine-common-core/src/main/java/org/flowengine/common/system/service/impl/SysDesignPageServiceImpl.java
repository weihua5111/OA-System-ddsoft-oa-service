package org.flowengine.common.system.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.system.domain.bo.SysDesignPageBo;
import org.flowengine.common.system.domain.bo.SysDesignPageVersionBo;
import org.flowengine.common.system.domain.vo.SysDesignPageVo;
import org.flowengine.common.system.domain.vo.SysDesignPageVersionVo;
import org.flowengine.common.system.service.ISysDesignPageService;

import java.util.List;

/**
 * 设计页面Service实现（存根）
 *
 * <p>此类为 FlowEngine 系统的 Page 服务桩实现，仅用于编译兼容性。
 * 实际的 Page 服务由 flowengine-system 模块提供，本类不注册为 Spring Bean。
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
public class SysDesignPageServiceImpl implements ISysDesignPageService {

    @Override
    public SysDesignPageVo selectDesignPageById(Long pageId) {
        return null;
    }

    @Override
    public List<SysDesignPageVo> selectDesignPageList(SysDesignPageVo vo) {
        return List.of();
    }

    @Override
    public int insertDesignPage(SysDesignPageVo vo) {
        return 0;
    }

    @Override
    public int updateDesignPage(SysDesignPageVo vo) {
        return 0;
    }

    @Override
    public int deleteDesignPageById(Long pageId) {
        return 0;
    }

    @Override
    public int deleteDesignPageByIds(List<Long> pageIds) {
        return 0;
    }

    @Override
    public R<SysDesignPageVo> save(SysDesignPageBo bo) {
        return R.ok();
    }

    @Override
    public R<SysDesignPageVo> getById(String id) {
        return R.ok();
    }

    @Override
    public R<Void> deleteById(String id) {
        return R.ok();
    }

    @Override
    public R<SysDesignPageVersionVo> saveVersion(SysDesignPageVersionBo bo) {
        return R.ok();
    }

    @Override
    public R<List<SysDesignPageVersionVo>> getVersionsByPageId(String pageId) {
        return R.ok(List.of());
    }

    @Override
    public R<Void> deleteVersion(String pageId, String versionId) {
        return R.ok();
    }
}
