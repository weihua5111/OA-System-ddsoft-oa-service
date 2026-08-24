package org.flowengine.oaproject.task.application.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.oaproject.task.application.dto.OaTaskNotifyCreateDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskNotifyRuleDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskNotifyRuleVO;
import org.flowengine.oaproject.task.application.dto.OaTaskNotifyVO;

import java.util.List;

/**
 * 通知服务（B-P3-02：渠道/规则/免打扰/合并/分级 + IM 同步适配扩展点）
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface OaTaskNotifyService {

    /**
     * 发送单条通知（批量推送由 sendBatch 内部并入）。
     *
     * @return 通知ID
     */
    Long sendOne(OaTaskNotifyCreateDTO dto);

    /**
     * 批量发送，内部按用户规则做合并与免打扰抑制，并析出 IM 同步投放。
     */
    void sendBatch(List<OaTaskNotifyCreateDTO> dtos);

    /**
     * 分页查询当前用户通知。
     */
    IPage<OaTaskNotifyVO> listMy(long userId, long pageNo, long pageSize, Integer readFlag, Integer level, String channel);

    /**
     * 标记单条/全部已读。
     */
    void markRead(Long userId, Long notifyId);

    /**
     * 查询用户通知规则。
     */
    List<OaTaskNotifyRuleVO> listRule(Long userId);

    /**
     * 保存用户通知规则（有 id 更新、无 id 新增）。
     */
    void saveRule(OaTaskNotifyRuleDTO dto, Long userId);

    /**
     * IM 同步投放扩展点：默认无实现（备注日志）。若项目接入企微/IM 消息 SDK，
     * 可通过实现并注入同一接口的更强实现替换，实现多渠道触达。
     */
    void syncToIm(OaTaskNotifyCreateDTO dto, boolean suppressed);
}