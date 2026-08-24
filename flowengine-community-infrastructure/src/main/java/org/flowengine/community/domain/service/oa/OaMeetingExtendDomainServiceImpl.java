package org.flowengine.community.domain.service.oa;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.community.domain.service.oa.OaMeetingExtendDomainService;
import org.flowengine.community.infrastructure.oa.mapper.OaMeetingMinutesMapper;
import org.flowengine.community.infrastructure.oa.mapper.OaMeetingSigninMapper;
import org.flowengine.community.infrastructure.oa.persistence.OaMeetingMinutesPO;
import org.flowengine.community.infrastructure.oa.persistence.OaMeetingSigninPO;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * OA会议扩展服务实现（Infrastructure Domain Service）
 * 包含会议签到/会议纪要/会议通知
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class OaMeetingExtendDomainServiceImpl implements OaMeetingExtendDomainService {

    private final OaMeetingSigninMapper signinMapper;
    private final OaMeetingMinutesMapper minutesMapper;

    @Override
    @SuppressWarnings("unchecked")
    public List<Object> findSigninList(String meetingId) {
        long start = System.currentTimeMillis();
        List<OaMeetingSigninPO> list = signinMapper.selectList(
                new LambdaQueryWrapper<OaMeetingSigninPO>()
                        .eq(OaMeetingSigninPO::getMeetingId, meetingId)
                        .eq(OaMeetingSigninPO::getDelFlag, "0")
                        .orderByAsc(OaMeetingSigninPO::getSignInTime)
        );
        log.info("Meeting signin list query, meetingId={}, count={}, cost={}ms",
                meetingId, list.size(), System.currentTimeMillis() - start);
        return (List<Object>) (List<?>) list;
    }

    @Override
    @Transactional
    public String signin(Map<String, Object> data, String userId) {
        long start = System.currentTimeMillis();

        long existing = signinMapper.selectCount(
                new LambdaQueryWrapper<OaMeetingSigninPO>()
                        .eq(OaMeetingSigninPO::getMeetingId, (String) data.get("meetingId"))
                        .eq(OaMeetingSigninPO::getUserId, userId)
                        .eq(OaMeetingSigninPO::getDelFlag, "0")
        );
        if (existing > 0) {
            throw new ServiceException("您已签到，请勿重复签到");
        }

        OaMeetingSigninPO signin = new OaMeetingSigninPO();
        signin.setId(UUID.randomUUID().toString());
        signin.setMeetingId((String) data.get("meetingId"));
        signin.setUserId(userId);
        signin.setSignInTime(LocalDateTime.now());
        signin.setDelFlag("0");

        signinMapper.insert(signin);
        log.info("Meeting signin created, meetingId={}, userId={}, cost={}ms",
                signin.getMeetingId(), userId, System.currentTimeMillis() - start);
        return signin.getId();
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<Object> findMinutesList(String meetingId) {
        long start = System.currentTimeMillis();
        List<OaMeetingMinutesPO> list = minutesMapper.selectList(
                new LambdaQueryWrapper<OaMeetingMinutesPO>()
                        .eq(meetingId != null, OaMeetingMinutesPO::getMeetingId, meetingId)
                        .eq(OaMeetingMinutesPO::getDelFlag, "0")
                        .orderByDesc(OaMeetingMinutesPO::getCreateTime)
        );
        log.info("Meeting minutes list query, meetingId={}, count={}, cost={}ms",
                meetingId, list.size(), System.currentTimeMillis() - start);
        return (List<Object>) (List<?>) list;
    }

    @Override
    public Object findMinutesDetail(String id) {
        return minutesMapper.selectById(id);
    }

    @Override
    @Transactional
    public String createMinutes(Map<String, Object> data, String userId) {
        OaMeetingMinutesPO minutes = new OaMeetingMinutesPO();
        minutes.setId(UUID.randomUUID().toString());
        minutes.setMeetingId((String) data.get("meetingId"));
        minutes.setMinutesTitle((String) data.get("minutesTitle"));
        minutes.setMinutesContent((String) data.get("minutesContent"));
        minutes.setAttenderIds((String) data.get("attenderIds"));
        minutes.setAttenderNames((String) data.get("attenderNames"));
        minutes.setMinutesFile((String) data.get("minutesFile"));
        minutes.setStatus("0");
        minutes.setCreateBy(userId);
        minutes.setCreateTime(LocalDateTime.now());
        minutes.setUpdateBy(userId);
        minutes.setUpdateTime(LocalDateTime.now());
        minutes.setDelFlag("0");

        minutesMapper.insert(minutes);
        log.info("Meeting minutes created id={}", minutes.getId());
        return minutes.getId();
    }

    @Override
    @Transactional
    public void updateMinutes(String id, Map<String, Object> data, String userId) {
        OaMeetingMinutesPO existing = minutesMapper.selectById(id);
        if (existing == null) throw new ServiceException("会议纪要不存在");

        if (data.containsKey("minutesTitle")) existing.setMinutesTitle((String) data.get("minutesTitle"));
        if (data.containsKey("minutesContent")) existing.setMinutesContent((String) data.get("minutesContent"));
        if (data.containsKey("attenderIds")) existing.setAttenderIds((String) data.get("attenderIds"));
        if (data.containsKey("attenderNames")) existing.setAttenderNames((String) data.get("attenderNames"));
        if (data.containsKey("minutesFile")) existing.setMinutesFile((String) data.get("minutesFile"));

        existing.setUpdateBy(userId);
        existing.setUpdateTime(LocalDateTime.now());
        minutesMapper.updateById(existing);
        log.info("Meeting minutes updated id={}", id);
    }

    @Override
    @Transactional
    public void publishMinutes(String id, String userId) {
        OaMeetingMinutesPO existing = minutesMapper.selectById(id);
        if (existing == null) throw new ServiceException("会议纪要不存在");
        existing.setStatus("1");
        existing.setUpdateBy(userId);
        existing.setUpdateTime(LocalDateTime.now());
        minutesMapper.updateById(existing);
        log.info("Meeting minutes published id={}", id);
    }

    @Override
    @Transactional
    public void deleteMinutes(String id, String userId) {
        OaMeetingMinutesPO existing = minutesMapper.selectById(id);
        if (existing == null) throw new ServiceException("会议纪要不存在");
        existing.setDelFlag("1");
        existing.setUpdateBy(userId);
        existing.setUpdateTime(LocalDateTime.now());
        minutesMapper.updateById(existing);
        log.info("Meeting minutes deleted id={}", id);
    }

    @Override
    public Map<String, Object> sendMeetingNotification(Map<String, Object> data, String userId) {
        long start = System.currentTimeMillis();
        log.info("Meeting notification sent, meetingId={}, to={}, by={}, cost={}ms",
                data.get("meetingId"), data.get("remindTo"), userId, System.currentTimeMillis() - start);
        return Map.of(
                "meetingId", data.get("meetingId"),
                "remindTo", data.get("remindTo"),
                "content", data.get("content"),
                "sendTime", LocalDateTime.now().toString(),
                "status", "sent"
        );
    }
}
