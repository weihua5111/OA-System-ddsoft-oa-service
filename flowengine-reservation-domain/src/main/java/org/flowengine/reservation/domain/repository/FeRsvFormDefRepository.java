package org.flowengine.reservation.domain.repository;

import org.flowengine.reservation.domain.common.PageResult;
import org.flowengine.reservation.domain.entity.FeRsvFormDef;

import java.util.List;

/**
 * 表单定义仓储。
 * 20261007-chenweihua：领域层只认这个端口，不认 Mapper。
 */
public interface FeRsvFormDefRepository {

    /**
     * 查某服务某类型的表单定义（只查未删除）。
     * 一个服务一段表单可以有多个版本行并存（改版即新增一行），
     * 本方法固定返回 version 最大的当前版本。
     *
     * @param serviceId 服务主键
     * @param formType  表单类型：apply / service / review
     * @return 当前版本表单定义，不存在返回 null
     */
    FeRsvFormDef selectByServiceAndType(Long serviceId, String formType);

    /**
     * 查某服务当前版本的全部表单定义（三段），供运行时配置组装使用。
     * 每种类型只返回 version 最大的那一条，历史版本要按版本号精确取，不在这里返回。
     *
     * @param serviceId 服务主键
     * @return 当前版本表单定义列表，无则返回空列表
     */
    List<FeRsvFormDef> listByServiceId(Long serviceId);

    /**
     * 按「服务+类型+版本」精确取一份表单快照。
     * 订单详情、历史订单查看都靠它还原下单当时的表单——
     * 拿到的是订单里记的 version，再取当前表单会因管理员改过表单而与历史数据对不上。
     *
     * @param serviceId 服务主键
     * @param formType  表单类型
     * @param version   表单版本号
     * @return 表单定义，不存在返回 null
     */
    FeRsvFormDef selectVersion(Long serviceId, String formType, Integer version);

    /**
     * 按主键查表单定义（只查未删除）。
     *
     * @param id 表单定义主键
     * @return 表单定义，不存在返回 null
     */
    FeRsvFormDef selectById(Long id);

    /**
     * 新增表单定义，version 从 1 起。
     *
     * @param formDef 表单定义实体
     * @return 影响行数
     */
    int insert(FeRsvFormDef formDef);

    /**
     * 更新表单定义。
     * formContent 变化时由调用方把 version 一并递增；
     * formOption 变化不得递增版本，理由见 FeRsvFormDef#formOption。
     *
     * @param formDef 表单定义实体，必须带 id
     * @return 影响行数
     */
    int update(FeRsvFormDef formDef);

    /**
     * 取某服务某类型的当前最大版本号。
     * 新增表单定义时用它决定初始版本（最大版本+1），
     * 让订单快照始终指向一个存在的版本。
     *
     * @param serviceId 服务主键
     * @param formType  表单类型
     * @return 最大版本号，无记录返回 0
     */
    int maxVersion(Long serviceId, String formType);

    /**
     * 逻辑删除表单定义，带 del_flag='0' 谓词。
     *
     * @param id 表单定义主键
     * @return 影响行数
     */
    int deleteById(Long id);

    /**
     * 分页查表单定义（仅未删除），供后台管理页跨服务浏览。
     *
     * @param pageNum  页码（从 1 开始）
     * @param pageSize 每页条数
     * @param serviceId 服务主键，为空则不限
     * @param formType  表单类型，为空则不限
     * @param keyword   标题/编码模糊匹配，为空则不限
     * @return 分页结果
     */
    PageResult<FeRsvFormDef> selectPage(int pageNum, int pageSize, Long serviceId, String formType, String keyword);
}
