package org.flowengine.system.service;

import org.flowengine.system.domain.bo.SysNoticeBo;
import org.flowengine.system.domain.vo.SysNoticeEventVo;

import java.util.List;

/** 公告/通知 Action 端口：传统发布与 AI 草稿共用领域模型，事件统一落库。 */
public interface NoticeGovernanceActionPort {
    int publish(SysNoticeBo bo, boolean aiOriginated);
    int update(SysNoticeBo bo);
    int remove(Long[] noticeIds);
    SysNoticeBo draft(String title, String content, String noticeType);
    List<SysNoticeEventVo> listEvents(Long noticeId);
}