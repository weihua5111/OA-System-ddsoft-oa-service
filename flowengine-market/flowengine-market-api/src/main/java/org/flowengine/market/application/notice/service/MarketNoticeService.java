package org.flowengine.market.application.notice.service;

import org.flowengine.common.result.PageResult;
import org.flowengine.market.application.common.vo.MarketNoticeVO;

import java.util.List;

/**
 * 市场公告服务接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface MarketNoticeService {

    /**
     * 分页查询公告
     *
     * @param keyword 关键字
     * @param pageNum  页码
     * @param pageSize 每页大小
     * @return 分页结果
     */
    PageResult<MarketNoticeVO> getNoticePage(String keyword, int pageNum, int pageSize);

    /**
     * 获取公告详情
     *
     * @param id 公告ID
     * @return 公告详情
     */
    MarketNoticeVO getNoticeDetail(String id);

    /**
     * 获取所有公告
     *
     * @return 公告列表
     */
    List<MarketNoticeVO> getAllNotices();
}
