package org.flowengine.im.domain.repository;

import org.flowengine.im.domain.model.row.ImGroupQuickApp;

import java.util.List;

/**
 * 群组快速应用仓储端口（第二十波 im9 R6-9 端口化）。
 *
 * <p>方法集取 {@code ImGroupQuickAppService} 实际调用到的 Mapper 入口最小子集，
 * 适配器 {@code ImGroupQuickAppRepositoryImpl} 逐字委托同一 {@code ImGroupQuickAppMapper}
 * （含 BaseMapper 的 insert/updateById/selectById/deleteById/selectBatchIds 与 XML 里的
 * selectEnabledByGroupId/checkAppExists），SQL 与异常语义零改动。</p>
 */
public interface ImGroupQuickAppRepository {

    /**
     * 工厂方法（第十四批 {@code create()} 同口径）：返回可被 MyBatis-Plus 映射的
     * PO 实例但只透出 {@link ImGroupQuickApp} 行接口，应用层不再引用 infra PO 类型。
     */
    ImGroupQuickApp create();

    /** 逐字委托 {@code selectEnabledByGroupId}（XML，含 enabled 过滤）。 */
    List<ImGroupQuickApp> selectEnabledByGroupId(String groupId);

    /** 逐字委托 {@code checkAppExists}（同名应用计数的注解/XML SQL 原样）。 */
    int checkAppExists(String groupId, String appName);

    /** 逐字委托 {@code insert}，主键回填等 MyBatis-Plus 行为原样保留。 */
    int insert(ImGroupQuickApp app);

    /** 逐字委托 {@code selectById}；未命中返回 null（与原调用口径一致）。 */
    ImGroupQuickApp selectById(String quickAppId);

    /** 逐字委托 {@code updateById}（全字段更新语义不变）。 */
    int updateById(ImGroupQuickApp app);

    /** 逐字委托 {@code deleteById}。 */
    int deleteById(String quickAppId);

    /** 20261227-chenweihua：quick_app_id 为 varchar，按字符串主键批量查询。 */
    List<ImGroupQuickApp> selectBatchIds(List<String> ids);
}
