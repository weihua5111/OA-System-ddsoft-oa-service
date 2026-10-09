package org.flowengine.reservation.domain.repository;

import org.flowengine.reservation.domain.common.PageResult;
import org.flowengine.reservation.domain.entity.FeRsvPortal;

import java.util.List;

/**
 * 门户配置仓储。
 * 20261007-chenweihua：领域层只认这个端口，不认 Mapper。
 * application 层全程依赖注入本接口而非 FeRsvPortalMapper，依赖方向才是单向的。
 */
public interface FeRsvPortalRepository {

    /**
     * 按 portal_key 查门户（只查未删除）。
     *
     * @param portalKey 门户标识
     * @return 门户实体，不存在返回 null
     */
    FeRsvPortal selectByPortalKey(String portalKey);

    /**
     * 按主键查门户（只查未删除）。
     *
     * @param id 门户主键
     * @return 门户实体，不存在返回 null
     */
    FeRsvPortal selectById(Long id);

    /**
     * 列出某业务形态下的所有门户，用于后台管理页按形态筛选。
     *
     * @param bizForm 业务形态，为空则不限
     * @return 门户列表，按创建时间倒序
     */
    List<FeRsvPortal> listByBizForm(String bizForm);

    /**
     * 分页查门户。
     * 实现需排除 jsonb 大字段（colorTokens/layoutBlocks 等）——
     * 列表页只展示名称与状态，拉全文既拖慢查询又白占网络。
     *
     * @param pageNum  页码（从 1 开始）
     * @param pageSize 每页条数
     * @param bizForm 业务形态，为空则不限
     * @param keyword 名称/编码模糊匹配，为空则不限
     * @return 分页结果
     */
    PageResult<FeRsvPortal> selectPage(int pageNum, int pageSize, String bizForm, String keyword);

    /**
     * 新增门户。jsonb 列走手写 SQL。
     *
     * @param portal 门户实体
     * @return 影响行数
     */
    int insert(FeRsvPortal portal);

    /**
     * 整行更新门户。jsonb 列走手写 SQL。
     *
     * @param portal 门户实体，必须带 id
     * @return 影响行数
     */
    int update(FeRsvPortal portal);

    /**
     * 逻辑删除门户。
     * 显式 set del_flag='1' 而非依赖 @TableLogic，理由见 FeRsvPortal#delFlag 注释。
     * 带 del_flag='0' 谓词，避免重复删除时静默成功导致调用方误判。
     *
     * @param id 门户主键
     * @return 影响行数
     */
    int deleteById(Long id);

    /**
     * portal_key 是否已被占用。
     * portal_key 是对外访问键，重复会导致两个门户抢同一个地址，
     * 且外部人员已经拿到链接后再变更影响面不可控，故新增前必须查重。
     *
     * @param portalKey     待校验的门户标识
     * @param excludePortalId 校验修改时排除自身主键，新增传 null
     * @return true=已存在
     */
    boolean existsByPortalKey(String portalKey, Long excludePortalId);

    /**
     * 是否存在以指定门户为上级的子门户。
     * 删除前必须校验：有子门户时直接删会让子门户的 parent_id 指向一条已删记录，
     * 级联合并时静默断链，子门户的字体圆角会突然回落到形态默认档且无人知道发生了什么。
     *
     * @param parentId 上级门户主键
     * @return true=存在子门户
     */
    boolean existsChild(Long parentId);
}
