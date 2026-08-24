package org.flowengine.app.web.service;

import org.flowengine.app.web.domain.bo.NewtabAppBo;
import org.flowengine.app.web.domain.entity.NewtabApp;
import org.flowengine.app.web.domain.vo.NewtabAppVo;
import org.flowengine.app.web.mapper.NewtabAppMapper;
import com.baomidou.mybatisplus.spring.service.IService;
import java.util.List;

/**
 * 新标签页应用Service接口
 *
 * @author 陈伟华
 */
public interface INewtabAppService extends IService<NewtabApp> {

    /**
     * 创建应用
     *
     * @param bo 应用信息
     * @return 结果
     */
    Long createApp(NewtabAppBo bo);

    /**
     * 更新应用
     *
     * @param bo 应用信息
     * @return 结果
     */
    boolean updateApp(NewtabAppBo bo);

    /**
     * 删除应用
     *
     * @param id 应用ID
     * @return 结果
     */
    boolean deleteApp(Long id);

    /**
     * 获取应用详情
     *
     * @param id 应用ID
     * @return 应用详情
     */
    NewtabAppVo getAppById(Long id);

    /**
     * 分页查询应用
     *
     * @param bo 查询条件
     * @return 应用列表
     */
    List<NewtabAppVo> queryPage(NewtabAppBo bo);

    /**
     * 查询所有应用
     *
     * @param keyword 关键字
     * @param status 状态
     * @return 应用列表
     */
    List<NewtabAppVo> queryList(String keyword, Integer status);

    /**
     * 切换应用状态
     *
     * @param id 应用ID
     * @param status 状态
     * @return 结果
     */
    boolean toggleStatus(Long id, Integer status);
}
