package org.flowengine.im.domain.repository;

import org.flowengine.im.domain.model.entity.ImMessageReport;

/**
 * IM 消息举报Repository。
 * 20261206-chenweihua
 */
public interface ImMessageReportRepository {

    /**
     * 保存举报记录。
     *
     * @return true-保存成功；false-该举报人已举报过这条消息（唯一约束冲突，幂等跳过）
     */
    boolean save(ImMessageReport report);
}
