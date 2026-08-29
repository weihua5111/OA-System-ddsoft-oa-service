package org.flowengine.system.service;

import org.flowengine.common.mybatis.core.page.PageQuery;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.system.domain.bo.SysServicePageConfigBo;
import org.flowengine.system.domain.vo.SysServicePageConfigVo;

/**
 * 服务页配置服务接口。
 *
 * <p>精简版：只保留"保存配置"和"读取配置"两个核心操作，不再区分草稿/发布/版本。</p>
 */
public interface ISysServicePageConfigService {

    /** 分页查询配置列表 */
    TableDataInfo<SysServicePageConfigVo> selectPageList(SysServicePageConfigBo bo, PageQuery pageQuery);

    /** 按主键查询 */
    SysServicePageConfigVo selectById(String id);

    /** 按 pageKey 查询（默认配置集） */
    SysServicePageConfigVo selectByPageKey(String pageKey);

    /** 保存配置（新建或更新），返回主键 */
    String saveConfig(SysServicePageConfigBo bo);

    /** 删除配置 */
    void deleteById(String id);
}
