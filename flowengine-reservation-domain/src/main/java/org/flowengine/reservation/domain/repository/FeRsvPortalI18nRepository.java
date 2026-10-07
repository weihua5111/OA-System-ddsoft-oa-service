package org.flowengine.reservation.domain.repository;

import org.flowengine.reservation.domain.entity.FeRsvPortalI18n;

import java.util.List;

/**
 * 门户文案多语言仓储。
 * 20261007-chenweihua：与门户主表仓储分开，避免门户主表仓储膨胀成什么都管的大接口。
 */
public interface FeRsvPortalI18nRepository {

    /**
     * 按门户与语言列出全部文案。
     *
     * @param portalId 门户主键
     * @param lang     语言码，为空则不限
     * @return 文案条目列表
     */
    List<FeRsvPortalI18n> listByPortalId(Long portalId, String lang);

    /**
     * 列出某门户某语言下指定分组的文案。
     * 配置页按分组分区编辑时用，避免捞出全部分组再在内存里筛。
     *
     * @param portalId   门户主键
     * @param lang       语言码
     * @param labelGroup 文案分组 nav/action/status/field
     * @return 文案条目列表
     */
    List<FeRsvPortalI18n> listByGroup(Long portalId, String lang, String labelGroup);

    /**
     * 整批覆盖某门户某语言的文案。
     * 采用「先删后插」而非逐条 upsert：配置页保存是一次性提交全量，
     * 差量比对没有收益，而 upsert 要处理键增删改三种情况，代码量翻倍还容易漏删。
     *
     * @param portalId 门户主键
     * @param lang     语言码
     * @param items    文案条目，调用方需保证已按「键唯一」去重
     * @return 影响行数
     */
    int replaceByPortalIdAndLang(Long portalId, String lang, List<FeRsvPortalI18n> items);
}
