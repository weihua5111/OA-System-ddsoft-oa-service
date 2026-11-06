package org.flowengine.crm.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.crm.api.vo.CrmBlessingHolidayVO;
import org.flowengine.crm.api.vo.CrmBlessingHolidayVO;
import org.flowengine.crm.application.cmd.BlessingHolidayCmd;
import org.flowengine.crm.domain.common.PageResult;
import org.flowengine.crm.domain.entity.FeCrmBlessingHoliday;
import org.flowengine.crm.domain.enums.BlessingDateTypeEnum;
import org.flowengine.crm.domain.query.BlessingHolidayQuery;
import org.flowengine.crm.domain.repository.FeCrmBlessingHolidayRepository;
import org.flowengine.crm.domain.support.CrmFlagSupport;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * 节假日清单应用服务（BP-07）。
 *
 * <p>20261102-chenweihua：编排领域动作与事务边界，<b>只注入 Repository 端口</b>
 * （规范 R4：出现任何持久化实现字段即违规）。
 *
 * <p><b>日期展示文案由服务端生成</b>：原型表格里写的是「农历 正月初一」这类，
 * 让前端传的话，改了日期没改文案，表格上就是「农历 正月初一」配着公历 10 月 01 日。
 *
 * <p><b>列表不按登录人收敛</b>（20261106-chenweihua 审计 C-2 豁免档）：节假日是全员共用的日历配置，
 * 表里只有 create_by（谁录的）而没有归属人 / 部门列 —— 把录入人当归属去过滤，
 * 结果是别人录的节假日我看不到，而这份清单本来就是要所有人看到的。
 */
@Slf4j
/**
 * 20261102-chenweihua：显式 Bean 名，CRM 模块统一 crm 前缀。
 * Spring 默认取「首字母小写的类名」当 Bean 名，与其它模块同名类会直接抢名导致启动失败。
 */
@Service("crmBlessingHolidayApplicationService")
@RequiredArgsConstructor
public class BlessingHolidayApplicationService {

    private final FeCrmBlessingHolidayRepository holidayRepository;

    /** 逻辑删除标记：0 有效 */
    private static final String NOT_DELETED = "0";

    /** 分页上限：超过这个条数的翻页请求一律截断，避免一次拉爆内存 */
    private static final int MAX_PAGE_SIZE = 200;

    /** 未指定每页条数时的默认值 */
    private static final int DEFAULT_PAGE_SIZE = 10;

    /** 列表查询的行数上限 */
    private static final int LIST_LIMIT = 1000;

    /** 农历月名（正月 = 1 … 腊月 = 12），与原型《新增节假日》面板的下拉一致 */
    private static final String[] LUNAR_MONTH_NAMES = {
        "正月", "二月", "三月", "四月", "五月", "六月", "七月", "八月", "九月", "十月", "冬月", "腊月"
    };

    /** 农历日名的个位 */
    private static final String LUNAR_DAY_UNITS = "一二三四五六七八九";

    /**
     * 分页查节假日清单。
     *
     * <p>20261102-chenweihua：直接出 VO 而不是领域实体 ——
     * 短信祝福 / 邮件祝福两个开关在库里是 char(1)，接口层要出 boolean（契约「标志位 JSON 一律 boolean」），
     * 让前端自己判 '1' / '0' 的话，两处各判一次迟早有一处判反。
     */
    public PageResult<CrmBlessingHolidayVO> page(int pageNum, int pageSize, BlessingHolidayQuery query) {
        PageResult<FeCrmBlessingHoliday> result = holidayRepository.selectPage(
                normalizePageNum(pageNum), normalizePageSize(pageSize), query);
        List<CrmBlessingHolidayVO> rows = new ArrayList<>();
        for (FeCrmBlessingHoliday row : result.getRows()) {
            rows.add(toVo(row));
        }
        return PageResult.of(rows, result.getTotal(), result.getPageNum(), result.getPageSize());
    }

    /** 查节假日清单列表 */
    public List<CrmBlessingHolidayVO> list(BlessingHolidayQuery query) {
        List<FeCrmBlessingHoliday> rows = holidayRepository.selectList(query);
        List<CrmBlessingHolidayVO> result = new ArrayList<>();
        for (FeCrmBlessingHoliday row : rows) {
            result.add(toVo(row));
        }
        return result.size() > LIST_LIMIT ? result.subList(0, LIST_LIMIT) : result;
    }

    /** 节假日详情 */
    public CrmBlessingHolidayVO detail(Long id) {
        return toVo(requireExists(id));
    }

    /** 领域实体 → VO */
    private CrmBlessingHolidayVO toVo(FeCrmBlessingHoliday entity) {
        CrmBlessingHolidayVO vo = new CrmBlessingHolidayVO();
        vo.setId(entity.getId());
        vo.setHolidayName(entity.getHolidayName());
        vo.setDateType(entity.getDateType());
        vo.setDateMonth(entity.getDateMonth());
        vo.setDateDay(entity.getDateDay());
        vo.setDateText(entity.getDateText());
        vo.setSmsEnabled(CrmFlagSupport.isOn(entity.getSmsEnabled()));
        vo.setSmsContent(entity.getSmsContent());
        vo.setEmailEnabled(CrmFlagSupport.isOn(entity.getEmailEnabled()));
        vo.setEmailContent(entity.getEmailContent());
        vo.setRemark(entity.getRemark());
        vo.setSortOrder(entity.getSortOrder());
        vo.setCreateTime(entity.getCreateTime());
        vo.setUpdateTime(entity.getUpdateTime());
        return vo;
    }

    /**
     * 新增节假日。
     *
     * @param cmd 节日内容
     * @return 新记录 id
     */
    @Transactional(rollbackFor = Exception.class)
    public Long create(BlessingHolidayCmd cmd) {
        validate(cmd);
        FeCrmBlessingHoliday entity = new FeCrmBlessingHoliday();
        fill(entity, cmd);
        entity.setCreateBy(currentUserId());
        entity.setDelFlag(NOT_DELETED);
        entity.setVersion(0);
        holidayRepository.insert(entity);
        return entity.getId();
    }

    /**
     * 修改节假日。
     *
     * <p>20261102-chenweihua：弹窗里的字段（名称 / 日期 / 短信祝福 / 邮件祝福 / 备注）
     * 全部可见，所以这里是**全量覆盖**而不是「没传的字段保持原值」——
     * 用户把备注清空就是要清空，留着旧值才是 bug。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(BlessingHolidayCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("节假日 id 不能为空");
        }
        FeCrmBlessingHoliday entity = requireExists(cmd.getId());
        validate(cmd);
        fill(entity, cmd);
        entity.setUpdateBy(currentUserId());
        holidayRepository.update(entity);
    }

    /** 逻辑删除节假日 */
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id) {
        requireExists(id);
        holidayRepository.deleteById(id);
    }

    /**
     * 入参 → 实体。
     *
     * <p>20261102-chenweihua：展示文案在这里按日期类型与月日生成，
     * 前端传什么都不认 —— 文案与日期不一致是这类表格最容易出的错。
     */
    private void fill(FeCrmBlessingHoliday entity, BlessingHolidayCmd cmd) {
        String dateType = normalizeDateType(cmd.getDateType());
        int month = cmd.getDateMonth() == null ? 0 : cmd.getDateMonth();
        int day = cmd.getDateDay() == null ? 0 : cmd.getDateDay();
        entity.setHolidayName(cmd.getHolidayName().trim());
        entity.setDateType(dateType);
        entity.setDateMonth(month);
        entity.setDateDay(day);
        entity.setDateText(buildDateText(dateType, month, day));
        entity.setSmsEnabled(CrmFlagSupport.toFlag(Boolean.TRUE.equals(cmd.getSmsEnabled()), CrmFlagSupport.FLAG_OFF));
        entity.setSmsContent(cmd.getSmsContent());
        entity.setEmailEnabled(CrmFlagSupport.toFlag(Boolean.TRUE.equals(cmd.getEmailEnabled()), CrmFlagSupport.FLAG_OFF));
        entity.setEmailContent(cmd.getEmailContent());
        entity.setRemark(cmd.getRemark());
        entity.setSortOrder(cmd.getSortOrder() == null ? 0 : cmd.getSortOrder());
    }

    /**
     * 必填与取值校验。
     *
     * <p>20261102-chenweihua：农历日最大三十、公历日最大三十一 ——
     * 「农历 三十一」根本不存在，写进去只会让节日永远匹配不上。
     */
    private void validate(BlessingHolidayCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("节假日信息不能为空");
        }
        if (StringUtils.isBlank(cmd.getHolidayName())) {
            throw new ServiceException("节日名称不能为空");
        }
        String dateType = normalizeDateType(cmd.getDateType());
        int month = cmd.getDateMonth() == null ? 0 : cmd.getDateMonth();
        int day = cmd.getDateDay() == null ? 0 : cmd.getDateDay();
        if (month < 1 || month > 12) {
            throw new ServiceException("月份取值非法：" + cmd.getDateMonth() + "（应为 1 ~ 12）");
        }
        int maxDay = BlessingDateTypeEnum.LUNAR.getCode().equals(dateType) ? 30 : 31;
        if (day < 1 || day > maxDay) {
            throw new ServiceException("日期取值非法：" + cmd.getDateDay()
                    + "（" + BlessingDateTypeEnum.ofCode(dateType).getLabel() + "应为 1 ~ " + maxDay + "）");
        }
    }

    /** 日期类型取值校验：留空取公历 */
    private String normalizeDateType(String dateType) {
        if (StringUtils.isBlank(dateType)) {
            return BlessingDateTypeEnum.SOLAR.getCode();
        }
        BlessingDateTypeEnum type = BlessingDateTypeEnum.ofCode(dateType);
        if (type == null) {
            throw new ServiceException("日期类型取值非法：" + dateType);
        }
        return type.getCode();
    }

    /**
     * 生成日期展示文案。
     *
     * <p>20261102-chenweihua：公历写「公历 10月01日」，农历写「农历 正月初一」，
     * 与原型表格里的写法一致。
     */
    private String buildDateText(String dateType, int month, int day) {
        if (BlessingDateTypeEnum.LUNAR.getCode().equals(dateType)) {
            return "农历 " + lunarMonthName(month) + lunarDayName(day);
        }
        return "公历 " + pad(month) + "月" + pad(day) + "日";
    }

    /** 两位补零 */
    private String pad(int value) {
        return value < 10 ? "0" + value : String.valueOf(value);
    }

    /** 农历月名 */
    private String lunarMonthName(int month) {
        if (month < 1 || month > LUNAR_MONTH_NAMES.length) {
            return String.valueOf(month);
        }
        return LUNAR_MONTH_NAMES[month - 1];
    }

    /**
     * 农历日名。
     *
     * <p>20261102-chenweihua：初一…初十、十一…十九、二十、廿一…廿九、三十各叫各的，
     * 统一按农历习惯写，页面上的日期读起来才像日历。
     *
     * <p><b>初一与十一是两回事</b>：1 ~ 10 是「初X」，11 ~ 19 是「十X」，
     * 21 ~ 29 是「廿X」—— 按「个位取模」写会把初一算成十一，
     * 表格上就出现「农历 十月十一」这种根本不存在的日子。
     */
    private String lunarDayName(int day) {
        if (day <= 10) {
            return day == 10 ? "初十" : "初" + LUNAR_DAY_UNITS.charAt(day - 1);
        }
        if (day < 20) {
            return "十" + LUNAR_DAY_UNITS.charAt(day - 11);
        }
        if (day == 20) {
            return "二十";
        }
        if (day < 30) {
            return "廿" + LUNAR_DAY_UNITS.charAt(day - 21);
        }
        return "三十";
    }

    /** 按主键查，不存在抛业务异常 */
    private FeCrmBlessingHoliday requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("节假日 id 不能为空");
        }
        FeCrmBlessingHoliday holiday = holidayRepository.selectById(id);
        if (holiday == null) {
            throw new ServiceException("节假日不存在或已删除");
        }
        return holiday;
    }

    /** 当前登录人 id，取不到返回 null */
    private Long currentUserId() {
        try {
            return LoginHelper.getUserId();
        } catch (Exception e) {
            return null;
        }
    }

    private int normalizePageSize(int pageSize) {
        if (pageSize <= 0) {
            return DEFAULT_PAGE_SIZE;
        }
        return Math.min(pageSize, MAX_PAGE_SIZE);
    }

    private int normalizePageNum(int pageNum) {
        return pageNum <= 0 ? 1 : pageNum;
    }
}
