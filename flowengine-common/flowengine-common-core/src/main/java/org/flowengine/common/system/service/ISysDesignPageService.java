package org.flowengine.common.system.service;

import org.flowengine.common.core.domain.R;
import org.flowengine.common.system.domain.bo.SysDesignPageBo;
import org.flowengine.common.system.domain.bo.SysDesignPageVersionBo;
import org.flowengine.common.system.domain.vo.SysDesignPageVo;
import org.flowengine.common.system.domain.vo.SysDesignPageVersionVo;

import java.util.List;

/**
 * 设计页面Service接口
 *
 * @author Michelle.Chung
 */
public interface ISysDesignPageService {

    /**
     * 根据ID查询设计页面
     */
    SysDesignPageVo selectDesignPageById(Long pageId);

    /**
     * 查询设计页面列表
     */
    List<SysDesignPageVo> selectDesignPageList(SysDesignPageVo vo);

    /**
     * 新增设计页面
     */
    int insertDesignPage(SysDesignPageVo vo);

    /**
     * 修改设计页面
     */
    int updateDesignPage(SysDesignPageVo vo);

    /**
     * 删除设计页面
     */
    int deleteDesignPageById(Long pageId);

    /**
     * 批量删除设计页面
     */
    int deleteDesignPageByIds(List<Long> pageIds);

    /**
     * 保存设计页面（兼容BO）
     */
    R<SysDesignPageVo> save(SysDesignPageBo bo);

    /**
     * 根据ID获取设计页面（兼容String类型ID）
     */
    R<SysDesignPageVo> getById(String id);

    /**
     * 删除设计页面（兼容String类型ID）
     */
    R<Void> deleteById(String id);

    /**
     * 保存页面版本快照
     */
    R<SysDesignPageVersionVo> saveVersion(SysDesignPageVersionBo bo);

    /**
     * 获取页面版本列表
     */
    R<List<SysDesignPageVersionVo>> getVersionsByPageId(String pageId);

    /**
     * 删除页面版本
     */
    R<Void> deleteVersion(String pageId, String versionId);
}
