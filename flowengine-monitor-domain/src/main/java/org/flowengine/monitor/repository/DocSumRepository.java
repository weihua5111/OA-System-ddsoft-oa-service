package org.flowengine.monitor.repository;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * 文档统计仓储接口
 * <p>领域层通过此接口访问文档统计数据，隔离 Infrastructure 实现细节。
 * <p>方法参数/返回值全部使用 Map、基本类型或 IPage，不直接引用 Infrastructure 的 PO 类型，
 * 确保 Domain 层不依赖 Infrastructure 层。
 */
public interface DocSumRepository {

    // ==================== 日统计 ====================

    /**
     * 查询日统计分页数据
     * @return List中每个元素为一个Map，包含PO的字段名→值映射
     */
    List<Map<String, Object>> selectDayList(String userName, String deptName,
            LocalDate startDate, LocalDate endDate, Integer status, Long currentUserId);

    /**
     * 查询日统计总数
     */
    long selectDayCount(String userName, String deptName,
            LocalDate startDate, LocalDate endDate, Integer status, Long currentUserId);

    /**
     * 根据ID查询日统计详情
     * @return Map形式的PO数据
     */
    Map<String, Object> selectDayById(String id);

    /**
     * 新增日统计记录
     * @param data 包含PO字段名→值的Map，内部生成UUID和审计字段
     */
    void insertDay(Map<String, Object> data);

    /**
     * 更新日统计记录（软删除或更新）
     * @param data 包含id和需要更新的字段的Map
     */
    void updateDayById(Map<String, Object> data);

    // ==================== 周统计 ====================

    /**
     * 查询周统计分页数据
     */
    List<Map<String, Object>> selectWeekList(String userName, String deptName,
            Integer year, Integer week, LocalDate startDate, LocalDate endDate,
            Integer status, Long currentUserId);

    /**
     * 查询周统计总数
     */
    long selectWeekCount(String userName, String deptName,
            Integer year, Integer week, LocalDate startDate, LocalDate endDate,
            Integer status, Long currentUserId);

    /**
     * 根据ID查询周统计详情
     */
    Map<String, Object> selectWeekById(String id);

    /**
     * 新增周统计记录
     */
    void insertWeek(Map<String, Object> data);

    /**
     * 更新周统计记录
     */
    void updateWeekById(Map<String, Object> data);

    // ==================== 月统计 ====================

    /**
     * 查询月统计分页数据
     */
    List<Map<String, Object>> selectMonthList(String userName, String deptName,
            Integer year, Integer month, Integer status, Long currentUserId);

    /**
     * 查询月统计总数
     */
    long selectMonthCount(String userName, String deptName,
            Integer year, Integer month, Integer status, Long currentUserId);

    /**
     * 根据ID查询月统计详情
     */
    Map<String, Object> selectMonthById(String id);

    /**
     * 新增月统计记录
     */
    void insertMonth(Map<String, Object> data);

    /**
     * 更新月统计记录
     */
    void updateMonthById(Map<String, Object> data);

    // ==================== 季度统计 ====================

    /**
     * 查询季度统计分页数据
     */
    List<Map<String, Object>> selectQuarterList(String userName, String deptName,
            Integer year, Integer quarter, Integer status, Long currentUserId);

    /**
     * 查询季度统计总数
     */
    long selectQuarterCount(String userName, String deptName,
            Integer year, Integer quarter, Integer status, Long currentUserId);

    /**
     * 根据ID查询季度统计详情
     */
    Map<String, Object> selectQuarterById(String id);

    /**
     * 新增季度统计记录
     */
    void insertQuarter(Map<String, Object> data);

    /**
     * 更新季度统计记录
     */
    void updateQuarterById(Map<String, Object> data);
}