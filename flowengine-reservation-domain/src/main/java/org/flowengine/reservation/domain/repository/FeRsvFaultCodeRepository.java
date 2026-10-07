package org.flowengine.reservation.domain.repository;

import org.flowengine.reservation.domain.entity.FeRsvFaultCode;

import java.util.List;

/**
 * 故障分类树仓储。
 * 20261007-chenweihua：领域层只认这个端口，不认 Mapper。
 */
public interface FeRsvFaultCodeRepository {

    /**
     * 列出全部分类（只查未删除且启用），供树选择器用。
     *
     * <p>返回平铺列表而非嵌套树：树形在前端组装更自然（el-tree 等组件直接吃平铺数据），
     * 后端再包一层树结构只是把同一份数据换个形状，多一次转换多一处可能出错的逻辑。
     *
     * @return 分类列表，按 sort 升序、主键升序
     */
    List<FeRsvFaultCode> listAll();

    /**
     * 列出某父节点的直接子分类。
     *
     * @param parentId 父节点 ID，为空表示查一级分类
     * @return 子分类列表
     */
    List<FeRsvFaultCode> listByParentId(Long parentId);

    /**
     * 查分类及其所有祖先的 ID 序列（不含自身），从根到本级有序。
     *
     * <p>统计要能「按任一层汇总」（如所有打印设备类故障），
     * 就必须知道每个分类的祖先链——只在内存里展开整棵树再回溯在节点数上千时成本高，
     * 而本表的父ID 链通常只有三四层，递归 CTE 一次查完最省事。
     *
     * @param id 分类主键
     * @return 祖先 ID 列表（根在前），不存在返回空列表
     */
    List<Long> listAncestorIds(Long id);

    /**
     * 按主键查（只查未删除）。
     *
     * @param id 分类主键
     * @return 分类实体，不存在返回 null
     */
    FeRsvFaultCode selectById(Long id);

    /**
     * 按编码查（只查未删除）。
     *
     * @param code 分类编码
     * @return 分类实体，不存在返回 null
     */
    FeRsvFaultCode selectByCode(String code);

    /**
     * 新增分类。
     *
     * @param faultCode 分类实体
     * @return 分类主键
     */
    Long insert(FeRsvFaultCode faultCode);

    /**
     * 整行更新分类。
     *
     * @param faultCode 分类实体，必须带 id
     * @return 影响行数
     */
    int update(FeRsvFaultCode faultCode);

    /**
     * 逻辑删除分类，带 del_flag='0' 谓词。
     *
     * @param id 分类主键
     * @return 影响行数
     */
    int deleteById(Long id);

    /**
     * 分类下是否还有子分类。
     *
     * <p>删除前必须查：删掉有子节点的分类会让子树成为孤儿，
     * 而孤儿节点既在分类树上不可见，也无法通过接口重新挂回——数据事实上丢失。
     *
     * @param parentId 父节点 ID
     * @return true=有子分类，不可删除
     */
    boolean hasChildren(Long parentId);
}