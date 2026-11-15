package org.flowengine.indicator.domain.repository;

import org.flowengine.indicator.domain.model.IndCaliber;
import org.flowengine.indicator.domain.model.IndCaliberVersion;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 20261115-chenweihua
 * 口径仓储端口。列表页批量取口径（findByIndicatorIds）避免 N+1。
 */
public interface IndCaliberRepository {

    List<IndCaliber> findByIndicatorId(String indicatorId);

    /** key = indicatorId；无口径的指标不出现在 map 中 */
    Map<String, List<IndCaliber>> findByIndicatorIds(Collection<String> indicatorIds);

    /**
     * 口径版本历史，按口径名称分组（LinkedHashMap 保持插入序）。
     * 契约 caliberVersions 的 cid 是口径名称而非 id，匹配不到时调用方取第一组兜底。
     */
    LinkedHashMap<String, List<IndCaliberVersion>> findVersionGroups(String indicatorId);

    /** 全量覆盖口径：软删旧行＋按列表顺序插新行 */
    void replaceAll(String indicatorId, List<IndCaliber> calibers);

    /** 追加口径版本记录（只增不改，任务书 §4.2-15） */
    void appendVersion(String indicatorId, String caliberName, IndCaliberVersion version);

    /** 指定口径的最新版本号（v1.x）；无记录返回 null */
    String findLatestVersion(String indicatorId, String caliberName);
}