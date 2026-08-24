package org.dromara.system.service;

import org.dromara.common.core.domain.R;
import org.dromara.common.mybatis.core.page.PageQuery;
import org.dromara.common.mybatis.core.page.TableDataInfo;
import org.dromara.system.domain.bo.SysDesignPageBo;
import org.dromara.system.domain.bo.SysDesignPageVersionBo;
import org.dromara.system.domain.vo.SysDesignPageVo;
import org.dromara.system.domain.vo.SysDesignPageVersionVo;

import java.util.List;

/**
 * 设计页面服务接口
 *
 * @author 陈伟华
 */
public interface ISysDesignPageService {

    /**
     * 保存设计页面
     */
    R<SysDesignPageVo> save(SysDesignPageBo bo);

    /**
     * 根据ID获取设计页面
     */
    R<SysDesignPageVo> getById(String id);

    /**
     * 根据ID删除设计页面
     */
    R<Void> deleteById(String id);

    /**
     * 保存页面版本快照
     */
    R<SysDesignPageVersionVo> saveVersion(SysDesignPageVersionBo bo);

    /**
     * 获取页面版本列表
     */
    List<SysDesignPageVersionVo> getVersionList(String pageId);

    /**
     * 获取页面版本列表
     */
    R<List<SysDesignPageVersionVo>> getVersionsByPageId(String pageId);

    /**
     * 删除页面版本
     */
    R<Void> deleteVersion(String pageId, String versionId);

    /**
     * 分页查询设计页面
     */
    TableDataInfo<SysDesignPageVo> queryPageList(SysDesignPageBo bo, PageQuery pageQuery);

    /**
     * 获取我的设计页面列表
     */
    List<SysDesignPageVo> getMyPages();
}