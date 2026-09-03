package org.flowengine.home.infrastructure.home.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.home.infrastructure.home.entity.FeHomePanelPO;

import java.util.List;

/**
 * 首页面板 Mapper。
 *
 * <p>归属基础设施层。SQL 实际定义在同名 XML（{@code FeHomePanelMapper.xml}）。
 *
 * @author 陈伟华
 * @since 2026-09-03
 */
@Mapper
public interface FeHomePanelMapper {

    /** 按用户 ID 查全部面板（含该用户级与全局级，user_id='' 即全局） */
    List<FeHomePanelPO> selectByUserId(@Param("userId") String userId);

    /** 取系统默认面板（is_default='1' AND user_id=''） */
    FeHomePanelPO selectDefaultPanel();

    /** 按编码取面板；优先返回该用户的，无则回退全局 */
    FeHomePanelPO selectByPanelCode(@Param("panelCode") String panelCode, @Param("userId") String userId);

    /** 插入；返回受影响行数，新 ID 写入 po.id */
    int insertPanel(FeHomePanelPO panel);

    /** 按主键更新名称/配置/默认位 */
    int updatePanel(FeHomePanelPO panel);

    /** 逻辑删除（del_flag='1'） */
    int deletePanel(@Param("panelId") Long panelId, @Param("userId") String userId);

    /**
     * 把当前用户所有面板的 is_default 置为 '0'，再把指定面板置 '1'。
     * 实现采用单语句两条 UPDATE，由数据库顺序执行。
     */
    int setDefaultPanel(@Param("panelId") Long panelId, @Param("userId") String userId);
}
