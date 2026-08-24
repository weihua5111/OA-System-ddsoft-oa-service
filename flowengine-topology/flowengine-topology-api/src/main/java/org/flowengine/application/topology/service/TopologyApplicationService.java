package org.flowengine.application.topology.service;

import org.flowengine.application.topology.dto.*;
import org.flowengine.domain.model.topology.aggregate.Topology;

import java.util.Map;

/**
 * 20260417-拓扑图应用服务接口
 */
public interface TopologyApplicationService {

    /**
     * 保存拓扑图（新增或更新）
     *
     * @param dto 保存请求
     * @param userId 用户ID
     * @param userName 用户名称
     * @return 拓扑图ID
     */
    Long saveTopology(TopologySaveDTO dto, Long userId, String userName);

    /**
     * 根据ID获取拓扑图详情
     *
     * @param id 拓扑图ID
     * @return 拓扑图详情
     */
    TopologyVO getTopologyById(Long id);

    /**
     * 分页查询拓扑图列表
     *
     * @param query 查询条件
     * @return 分页结果
     */
    Map<String, Object> queryTopologyPage(TopologyQueryDTO query);

    /**
     * 删除拓扑图（逻辑删除）
     *
     * @param ids 拓扑图ID数组
     * @return 是否成功
     */
    boolean deleteTopology(Long[] ids);

    /**
     * 增加查看次数
     *
     * @param id 拓扑图ID
     */
    void incrementLookCount(Long id);

    /**
     * 添加收藏
     *
     * @param topologyId 拓扑图ID
     * @param userId 用户ID
     * @param userName 用户名称
     */
    void addFavorite(Long topologyId, Long userId, String userName);

    /**
     * 取消收藏
     *
     * @param topologyId 拓扑图ID
     * @param userId 用户ID
     * @return 是否成功
     */
    boolean removeFavorite(Long topologyId, Long userId);

    /**
     * 获取收藏用户列表
     *
     * @param topologyId 拓扑图ID
     * @return 收藏用户列表
     */
    java.util.List<MemberDTO> getFavoriteUsers(Long topologyId);

    /**
     * 生成分享链接
     *
     * @param topologyId 拓扑图ID
     * @param baseUrl 基础URL
     * @return 分享链接VO
     */
    ShareUrlVO generateShareUrl(Long topologyId, String baseUrl);

    /**
     * 保存分享信息
     *
     * @param dto 分享请求
     * @param userId 用户ID
     * @param userName 用户名称
     * @return 分享信息ID
     */
    Long saveShareInfo(ShareSaveDTO dto, Long userId, String userName);

    /**
     * 取消分享
     *
     * @param shareId 分享ID
     * @return 是否成功
     */
    boolean cancelShare(Long shareId);

    /**
     * 根据分享码获取分享信息
     *
     * @param shareCode 分享码
     * @return 分享信息
     */
    ShareInfoVO getShareInfoByCode(String shareCode);

    /**
     * 校验分享访问权限
     *
     * @param shareCode 分享码
     * @param password 访问密码（可选）
     * @param userId 用户ID（可选）
     * @return 是否有权限
     */
    boolean checkShareAccess(String shareCode, String password, Long userId);

    /**
     * 根据条件查询拓扑图
     *
     * @param topologyName 拓扑图名称
     * @param types 类型列表
     * @param statuses 状态列表
     * @return 拓扑图列表
     */
    java.util.List<TopologyVO> findByCondition(String topologyName, String[] types, String[] statuses);
}
