package org.flowengine.market.application.notice.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.result.PageResult;
import org.flowengine.market.application.common.vo.MarketNoticeVO;
import org.flowengine.market.application.notice.service.MarketNoticeService;
import org.flowengine.market.infrastructure.mapper.MarketNoticeMapper;
import org.flowengine.market.infrastructure.persistence.MarketNoticePO;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 市场公告服务实现类
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service
@Primary
@RequiredArgsConstructor
public class MarketNoticeServiceImpl implements MarketNoticeService {

    private final MarketNoticeMapper noticeMapper;

    @Override
    public PageResult<MarketNoticeVO> getNoticePage(String keyword, int pageNum, int pageSize) {
        log.info("查询市场公告列表, keyword={}, pageNum={}, pageSize={}", keyword, pageNum, pageSize);
        return PageResult.empty(pageNum, pageSize);
    }

    @Override
    public MarketNoticeVO getNoticeDetail(String id) {
        log.info("获取市场公告详情, id={}", id);
        MarketNoticePO notice = noticeMapper.selectById(id);
        if (notice == null) {
            return null;
        }
        return convertToVO(notice);
    }

    @Override
    public List<MarketNoticeVO> getAllNotices() {
        log.info("获取所有市场公告");
        LambdaQueryWrapper<MarketNoticePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MarketNoticePO::getStatus, "published");
        wrapper.orderByDesc(MarketNoticePO::getPublishTime);
        List<MarketNoticePO> notices = noticeMapper.selectList(wrapper);
        return notices.stream()
                .map(this::convertToVO)
                .collect(Collectors.toList());
    }

    private MarketNoticeVO convertToVO(MarketNoticePO notice) {
        MarketNoticeVO vo = new MarketNoticeVO();
        vo.setId(notice.getId());
        vo.setTitle(notice.getTitle());
        vo.setContent(notice.getContent());
        vo.setNoticeType(notice.getType());
        vo.setPublishTime(notice.getPublishTime());
        vo.setCreateTime(notice.getCreateTime());
        return vo;
    }
}