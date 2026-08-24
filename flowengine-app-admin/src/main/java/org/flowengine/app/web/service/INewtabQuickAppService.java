package org.flowengine.app.web.service;

import org.flowengine.app.web.domain.bo.NewtabQuickAppBo;
import org.flowengine.app.web.domain.vo.NewtabQuickAppVo;

import java.util.List;

/**
 * 快捷应用Service接口
 * 20260515-陈伟华-快捷应用业务逻辑层
 *
 * @author 陈伟华
 * @date 2026-05-15
 */
public interface INewtabQuickAppService {

    /**
     * 查询当前用户的快捷应用列表
     * 20260515-陈伟华-按排序号升序返回
     *
     * @param source 来源:pc/mobile
     * @return 快捷应用列表
     */
    List<NewtabQuickAppVo> listByCurrentUser(String source);

    /**
     * 批量保存快捷应用
     * 20260515-陈伟华-先删除旧数据，再批量插入新数据
     *
     * @param list 快捷应用列表
     * @param source 来源:pc/mobile
     * @return 是否成功
     */
    boolean batchSave(List<NewtabQuickAppBo> list, String source);

    /**
     * 添加快捷应用
     * 20260515-陈伟华-添加单个快捷应用
     *
     * @param bo 快捷应用BO
     * @return 是否成功
     */
    boolean add(NewtabQuickAppBo bo);

    /**
     * 删除快捷应用
     * 20260515-陈伟华-从快捷栏移除应用
     *
     * @param id 快捷应用ID
     * @return 是否成功
     */
    boolean delete(Long id);

    /**
     * 更新排序
     * 20260515-陈伟华-拖拽排序后更新
     *
     * @param list 快捷应用列表
     * @return 是否成功
     */
    boolean updateSort(List<NewtabQuickAppBo> list);
}
