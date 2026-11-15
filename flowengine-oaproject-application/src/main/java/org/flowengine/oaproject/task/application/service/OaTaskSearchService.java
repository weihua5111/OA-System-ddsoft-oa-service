package org.flowengine.oaproject.task.application.service;

import org.flowengine.oaproject.task.application.dto.OaTaskVO;

import java.util.List;

/**
 * 任务全文检索（P2-13：标题/描述/编号/评论内容）
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface OaTaskSearchService {

    /** 关键词检索（pg_trgm 可用时走 GIN 索引，否则 ILIKE；数据范围服务端强制） */
    List<OaTaskVO> search(String keyword, int limit);
}